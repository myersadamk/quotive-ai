package io.github.myersadamk.quotive.data.repository;

import static io.github.myersadamk.quotive.domain.data.jooq.tables.Label.LABEL;

import com.pgvector.PGvector;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

/**
 * Repository for label embeddings used in semantic deduplication.
 *
 * <p>Stores 1024-dimensional vectors from mxbai-embed-large (Ollama) and provides
 * similarity search for finding near-duplicate labels within a pillar.
 *
 * <h2>Similarity Search</h2>
 * <p>Uses cosine distance via pgvector's {@code <=>} operator:
 * <pre>
 * cosine_distance = 1 - cosine_similarity
 * Range: [0, 2] where 0=identical, 1=orthogonal, 2=opposite
 * </pre>
 *
 * <p>To convert to similarity for threshold comparison:
 * <pre>
 * similarity = 1 - cosine_distance
 * </pre>
 *
 * <h2>Pillar Scoping</h2>
 * <p>Similarity searches are scoped to a single pillar (e.g., "mood") to avoid
 * cross-pillar matches. A mood value like "hopeful" should only match other
 * mood values, not a topic like "hope".
 *
 * @see QuoteEmbeddingRepository for quote-level semantic search
 */
@Slf4j
@Repository
public class LabelEmbeddingRepository {

    private final DSLContext dsl;

    public LabelEmbeddingRepository(DSLContext dsl) {
        this.dsl = dsl;
    }

    /**
     * Save a label embedding.
     *
     * @param labelId the label UUID
     * @param embedding 1024-dimensional vector
     * @param modelName embedding model identifier (e.g., "mxbai-embed-large")
     * @return number of rows affected
     */
    public int save(UUID labelId, float[] embedding, String modelName) {
        var pgVector = new PGvector(embedding);

        return dsl.connectionResult(connection -> {
            try (var stmt = connection.prepareStatement(
                    """
                    INSERT INTO label_embedding (label_id, embedding, model_name)
                    VALUES (?, ?::vector, ?)
                    ON CONFLICT (label_id) DO UPDATE SET
                    embedding = EXCLUDED.embedding, model_name = EXCLUDED.model_name
                    """)) {
                stmt.setObject(1, labelId);
                stmt.setObject(2, pgVector);
                stmt.setString(3, modelName);
                return stmt.executeUpdate();
            }
        });
    }

    /**
     * Check if an embedding exists for a label.
     *
     * @param labelId the label UUID
     * @return true if embedding exists
     */
    public boolean exists(UUID labelId) {
        return dsl.connectionResult(connection -> {
            try (var stmt = connection.prepareStatement(
                    """
                    SELECT 1 FROM label_embedding WHERE label_id = ?
                    """)) {
                stmt.setObject(1, labelId);
                try (var rs = stmt.executeQuery()) {
                    return rs.next();
                }
            }
        });
    }

    /**
     * Find the nearest label to a query vector within a pillar.
     *
     * <p>Returns the single closest label by cosine similarity, scoped to the
     * specified pillar. Returns empty if no labels exist in that pillar.
     *
     * @param pillar the pillar/category to search within (e.g., "mood")
     * @param queryVector 1024-dimensional query embedding
     * @return nearest match with similarity score, or empty if no labels in pillar
     */
    public Optional<NearestMatch> findNearest(String pillar, float[] queryVector) {
        var pgVector = new PGvector(queryVector);

        return dsl.connectionResult(connection -> {
            // Join with label table to filter by category (pillar)
            // Calculate similarity as 1 - cosine_distance
            try (var stmt = connection.prepareStatement(
                    """
                    SELECT l.id,
                           SUBSTRING(l.key FROM POSITION('.' IN l.key) + 1) AS value,
                           1 - (le.embedding <=> ?::vector) AS similarity
                    FROM label_embedding le
                    INNER JOIN label l ON le.label_id = l.id
                    WHERE l.category = ?
                    ORDER BY le.embedding <=> ?::vector
                    LIMIT 1
                    """)) {
                stmt.setObject(1, pgVector);
                stmt.setString(2, pillar);
                stmt.setObject(3, pgVector);

                try (var rs = stmt.executeQuery()) {
                    if (rs.next()) {
                        return Optional.of(extractNearestMatch(rs));
                    }
                    return Optional.empty();
                }
            }
        });
    }

    /**
     * Find labels missing embeddings, for backfill.
     *
     * <p>Returns a map of label ID to the raw value (without pillar prefix).
     * The value is extracted from the key after the first dot (e.g., "mood.calm" → "calm").
     *
     * @return map of label ID to value for labels needing embeddings
     */
    public Map<UUID, String> findLabelIdsMissingEmbedding() {
        return dsl.connectionResult(connection -> {
            try (var stmt = connection.prepareStatement(
                    """
                    SELECT l.id, SUBSTRING(l.key FROM POSITION('.' IN l.key) + 1) AS value
                    FROM label l
                    LEFT JOIN label_embedding le ON l.id = le.label_id
                    WHERE le.label_id IS NULL
                    ORDER BY l.category, l.key
                    """)) {

                var results = new LinkedHashMap<UUID, String>();
                try (var rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        results.put(rs.getObject(1, UUID.class), rs.getString(2));
                    }
                }
                return results;
            }
        });
    }

    /**
     * Find all pairs above a similarity threshold within a pillar.
     * Used for duplicate analysis during batch cleanup.
     *
     * @param pillar the pillar/category to analyze
     * @param threshold minimum similarity for a pair to be returned
     * @return list of similar pairs above threshold
     */
    public List<SimilarPair> findSimilarPairs(String pillar, double threshold) {
        // Convert similarity threshold to distance threshold
        // similarity = 1 - distance, so distance = 1 - similarity
        double distanceThreshold = 1.0 - threshold;

        return dsl.connectionResult(connection -> {
            try (var stmt = connection.prepareStatement(
                    """
                    SELECT l1.id AS id1, l2.id AS id2,
                           SUBSTRING(l1.key FROM POSITION('.' IN l1.key) + 1) AS value1,
                           SUBSTRING(l2.key FROM POSITION('.' IN l2.key) + 1) AS value2,
                           1 - (le1.embedding <=> le2.embedding) AS similarity
                    FROM label_embedding le1
                    INNER JOIN label l1 ON le1.label_id = l1.id
                    INNER JOIN label_embedding le2 ON le1.label_id < le2.label_id
                    INNER JOIN label l2 ON le2.label_id = l2.id
                    WHERE l1.category = ? AND l2.category = ?
                    AND (le1.embedding <=> le2.embedding) < ?
                    ORDER BY le1.embedding <=> le2.embedding
                    """)) {
                stmt.setString(1, pillar);
                stmt.setString(2, pillar);
                stmt.setDouble(3, distanceThreshold);

                var results = new java.util.ArrayList<SimilarPair>();
                try (var rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        results.add(new SimilarPair(
                                rs.getObject(1, UUID.class),
                                rs.getObject(2, UUID.class),
                                rs.getString(3),
                                rs.getString(4),
                                rs.getDouble(5)));
                    }
                }
                return results;
            }
        });
    }

    /**
     * Count embeddings for a pillar.
     *
     * @param pillar the pillar/category
     * @return count of labels with embeddings in this pillar
     */
    public long countByPillar(String pillar) {
        return dsl.select(org.jooq.impl.DSL.count())
                .from(org.jooq.impl.DSL.table("label_embedding").as("le"))
                .innerJoin(LABEL)
                .on(org.jooq.impl.DSL.field("le.label_id", UUID.class).eq(LABEL.ID))
                .where(LABEL.CATEGORY.eq(pillar))
                .fetchOne(0, Long.class);
    }

    /**
     * Delete all embeddings - for test cleanup only.
     */
    public void deleteAll() {
        dsl.execute("DELETE FROM label_embedding");
    }

    private NearestMatch extractNearestMatch(ResultSet rs) throws SQLException {
        return new NearestMatch(rs.getObject(1, UUID.class), rs.getString(2), rs.getDouble(3));
    }

    /**
     * Result of nearest neighbor search.
     *
     * @param labelId the matching label's UUID
     * @param value the label value (without pillar prefix)
     * @param similarity cosine similarity [0, 1] where 1 is identical
     */
    public record NearestMatch(UUID labelId, String value, double similarity) {}

    /**
     * A pair of similar labels found during duplicate analysis.
     *
     * @param labelId1 first label UUID
     * @param labelId2 second label UUID
     * @param value1 first label value
     * @param value2 second label value
     * @param similarity cosine similarity between them
     */
    public record SimilarPair(UUID labelId1, UUID labelId2, String value1, String value2, double similarity) {}
}
