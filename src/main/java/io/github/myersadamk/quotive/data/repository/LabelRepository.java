package io.github.myersadamk.quotive.data.repository;

import static io.github.myersadamk.quotive.domain.data.jooq.tables.Label.LABEL;
import static io.github.myersadamk.quotive.domain.data.jooq.tables.QuoteLabel.QUOTE_LABEL;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.domain.data.jooq.tables.records.LabelRecord;
import io.github.myersadamk.quotive.domain.label.model.Label;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

/**
 * jOOQ implementation of LabelRepository using DSLContext for type-safe SQL.
 */
@Slf4j
@Repository
public class LabelRepository {

    private final DSLContext dsl;

    public LabelRepository(DSLContext dsl) {
        this.dsl = dsl;
    }

    public Optional<Entity<UUID, Label>> findById(UUID id) {
        return dsl.selectFrom(LABEL).where(LABEL.ID.eq(id)).fetchOptional(this::toEntity);
    }

    public Optional<Entity<UUID, Label>> findByKeyAndCategory(String key, String category) {
        return dsl.selectFrom(LABEL)
                .where(LABEL.KEY.eq(key).and(LABEL.CATEGORY.eq(category)))
                .fetchOptional(this::toEntity);
    }

    public List<Entity<UUID, Label>> findByCategory(String category) {
        return dsl.selectFrom(LABEL).where(LABEL.CATEGORY.eq(category)).fetch(this::toEntity);
    }

    public List<Entity<UUID, Label>> findAll() {
        return dsl.selectFrom(LABEL).orderBy(LABEL.CATEGORY, LABEL.KEY).fetch(this::toEntity);
    }

    public long count() {
        return dsl.selectCount().from(LABEL).fetchOne(0, long.class);
    }

    /**
     * Upsert a label (insert or update on conflict).
     * Business provides data, database generates id.
     *
     * @param content label data (key, displayName, category)
     * @return complete Entity with database-generated metadata
     */
    public Entity<UUID, Label> save(Label content) {
        var record = dsl.insertInto(LABEL)
                .set(LABEL.KEY, content.key())
                .set(LABEL.DISPLAY_NAME, content.displayName())
                .set(LABEL.CATEGORY, content.category())
                .onConflict(LABEL.KEY, LABEL.CATEGORY)
                .doUpdate()
                .set(LABEL.DISPLAY_NAME, content.displayName())
                .returning()
                .fetchOne();

        return toEntity(record);
    }

    /**
     * Batch load labels by IDs.
     * Returns results in the same order as input IDs, with null for missing labels.
     *
     * @param ids list of label UUIDs
     * @return list of label entities (null for missing IDs)
     */
    public List<Entity<UUID, Label>> findByIds(List<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }

        var results = dsl.selectFrom(LABEL).where(LABEL.ID.in(ids)).fetch(this::toEntity);

        // Create a map for O(1) lookup
        var resultMap = new HashMap<UUID, Entity<UUID, Label>>();
        for (Entity<UUID, Label> entity : results) {
            resultMap.put(entity.id(), entity);
        }

        // Return in the same order as input IDs, null for missing
        return ids.stream().map(resultMap::get).toList();
    }

    /**
     * Batch load label IDs by quote IDs.
     * Returns a map of quote ID to list of label IDs.
     * The actual label entities will be loaded via separate DataLoader.
     *
     * <p>Performance: Executes single SQL query using IN clause with idx_quote_label_batch_fetch index.
     * Expected query: SELECT quote_id, label_id FROM quote_label WHERE quote_id IN (?, ?, ...) ORDER BY quote_id
     *
     * @param quoteIds list of quote UUIDs
     * @return map of quote ID to list of label IDs
     */
    public Map<UUID, List<UUID>> findLabelIdsByQuoteIds(List<UUID> quoteIds) {
        if (quoteIds.isEmpty()) {
            return Map.of();
        }

        long startTime = System.currentTimeMillis();
        log.debug("Batch loading labels for {} quotes", quoteIds.size());

        // Query returns rows with quote_id and label_id
        var results = dsl.select(QUOTE_LABEL.QUOTE_ID, QUOTE_LABEL.LABEL_ID)
                .from(QUOTE_LABEL)
                .where(QUOTE_LABEL.QUOTE_ID.in(quoteIds))
                .fetch(r -> new QuoteLabelIdPair(r.value1(), r.value2()));

        // Group by quote ID
        var map = new HashMap<UUID, List<UUID>>();
        for (QuoteLabelIdPair pair : results) {
            map.computeIfAbsent(pair.quoteId(), k -> new java.util.ArrayList<>())
                    .add(pair.labelId());
        }

        long elapsedMs = System.currentTimeMillis() - startTime;
        log.debug(
                "Loaded {} label associations for {} quotes in {}ms (avg {}/quote)",
                results.size(),
                quoteIds.size(),
                elapsedMs,
                quoteIds.isEmpty() ? 0 : results.size() / quoteIds.size());

        return map;
    }

    /**
     * Batch load labels with edge data (confidence, rationale) by quote IDs.
     * Returns a map of quote ID to list of label entities enriched with provenance metadata.
     *
     * <p>This method joins quote_label with label to fetch both catalog data and
     * assignment metadata in a single query. The resulting Label entities include
     * confidence and rationale from the quote_label edge table.
     *
     * <p>Performance: Executes single SQL query with INNER JOIN using idx_quote_label_batch_fetch index.
     * Expected query:
     * SELECT ql.quote_id, l.id, l.key, l.display_name, l.category, ql.confidence, ql.rationale
     * FROM quote_label ql INNER JOIN label l ON ql.label_id = l.id
     * WHERE ql.quote_id IN (?, ?, ...)
     *
     * @param quoteIds list of quote UUIDs
     * @return map of quote ID to list of label entities with edge data
     */
    public Map<UUID, List<Entity<UUID, Label>>> findLabelsByQuoteIdsWithEdgeData(List<UUID> quoteIds) {
        if (quoteIds.isEmpty()) {
            return Map.of();
        }

        long startTime = System.currentTimeMillis();
        log.debug("Batch loading labels with edge data for {} quotes", quoteIds.size());

        // Query returns rows with label data + edge data (confidence, rationale)
        var results = dsl.select(
                        QUOTE_LABEL.QUOTE_ID,
                        LABEL.ID,
                        LABEL.KEY,
                        LABEL.DISPLAY_NAME,
                        LABEL.CATEGORY,
                        QUOTE_LABEL.CONFIDENCE,
                        QUOTE_LABEL.RATIONALE,
                        LABEL.CREATED_AT,
                        LABEL.UPDATED_AT,
                        LABEL.IS_ACTIVE)
                .from(QUOTE_LABEL)
                .innerJoin(LABEL)
                .on(QUOTE_LABEL.LABEL_ID.eq(LABEL.ID))
                .where(QUOTE_LABEL.QUOTE_ID.in(quoteIds))
                .fetch(r -> {
                    UUID quoteId = r.value1();

                    // Build Label with edge data (confidence, rationale)
                    var label = Label.builder()
                            .key(r.value3())
                            .displayName(r.value4())
                            .category(r.value5())
                            .confidence(r.value6())
                            .rationale(r.value7())
                            .build();

                    // Build metadata using actual database columns
                    var metadata = new EntityMetadata(
                            r.value8().toInstant(), r.value9().toInstant(), r.value10());

                    Entity<UUID, Label> entity = new Entity<>(r.value2(), label, metadata);

                    return new QuoteLabelPair(quoteId, entity);
                });

        // Group by quote ID
        var map = new HashMap<UUID, List<Entity<UUID, Label>>>();
        for (QuoteLabelPair pair : results) {
            map.computeIfAbsent(pair.quoteId(), k -> new java.util.ArrayList<>())
                    .add(pair.label());
        }

        long elapsedMs = System.currentTimeMillis() - startTime;
        log.debug(
                "Loaded {} label entities with edge data for {} quotes in {}ms (avg {}/quote)",
                results.size(),
                quoteIds.size(),
                elapsedMs,
                quoteIds.isEmpty() ? 0 : results.size() / quoteIds.size());

        return map;
    }

    /**
     * Delete a label by ID.
     *
     * <p>Note: Embeddings cascade delete via FK constraint on label_embedding.
     * Quote-label associations should be deleted first via QuoteLabelRepository.
     *
     * @param id the label UUID
     * @return number of rows deleted (0 or 1)
     */
    public int deleteById(UUID id) {
        return dsl.deleteFrom(LABEL).where(LABEL.ID.eq(id)).execute();
    }

    /**
     * Delete all labels - for test cleanup only.
     */
    public void deleteAll() {
        dsl.deleteFrom(LABEL).execute();
    }

    private Entity<UUID, Label> toEntity(LabelRecord record) {
        var data = Label.builder()
                .key(record.getKey())
                .displayName(record.getDisplayName())
                .category(record.getCategory())
                .build();

        var metadata = new EntityMetadata(
                record.getCreatedAt().toInstant(), record.getUpdatedAt().toInstant(), record.getIsActive());

        return new Entity<>(record.getId(), data, metadata);
    }

    private record QuoteLabelIdPair(UUID quoteId, UUID labelId) {}

    private record QuoteLabelPair(UUID quoteId, Entity<UUID, Label> label) {}
}
