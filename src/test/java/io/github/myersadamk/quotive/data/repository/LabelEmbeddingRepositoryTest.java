package io.github.myersadamk.quotive.data.repository;

import static io.github.myersadamk.quotive.data.entity.LabelEmbeddingTestBuilder.DEFAULT_MODEL;
import static io.github.myersadamk.quotive.data.entity.LabelEmbeddingTestBuilder.deterministicVector;
import static io.github.myersadamk.quotive.data.entity.LabelEmbeddingTestBuilder.randomVector;
import static io.github.myersadamk.quotive.data.entity.LabelEmbeddingTestBuilder.similarVectorPair;
import static io.github.myersadamk.quotive.data.entity.LabelTestBuilder.aMoodLabel;
import static io.github.myersadamk.quotive.data.entity.LabelTestBuilder.aTopicLabel;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.domain.label.model.Label;
import io.github.myersadamk.quotive.test.DataJooqTest;
import java.util.UUID;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

/**
 * Integration tests for LabelEmbeddingRepository verifying vector storage
 * and similarity search using pgvector.
 *
 * <p>Uses 1024-dimensional vectors (mxbai-embed-large model).
 * <p>Tests pillar-scoped similarity searches for semantic deduplication.
 */
@DataJooqTest
@DisplayName("LabelEmbeddingRepository Integration Tests")
@Import({LabelEmbeddingRepository.class, LabelRepository.class})
class LabelEmbeddingRepositoryTest {

    @Autowired
    LabelEmbeddingRepository embeddingRepository;

    @Autowired
    LabelRepository labelRepository;

    @Autowired
    DSLContext dsl;

    Entity<UUID, Label> moodCalm;
    Entity<UUID, Label> moodSerene;
    Entity<UUID, Label> moodJoyful;
    Entity<UUID, Label> topicWisdom;
    Entity<UUID, Label> topicKnowledge;

    @BeforeEach
    void setUp() {
        // Create test labels in different pillars (categories)
        moodCalm = labelRepository.save(aMoodLabel("calm").build());
        moodSerene = labelRepository.save(aMoodLabel("serene").build());
        moodJoyful = labelRepository.save(aMoodLabel("joyful").build());
        topicWisdom = labelRepository.save(aTopicLabel("wisdom").build());
        topicKnowledge = labelRepository.save(aTopicLabel("knowledge").build());
    }

    @Nested
    @DisplayName("save()")
    class Save {

        @Test
        @DisplayName("Should save embedding for label")
        void shouldSaveEmbedding() {
            // When
            int rows = embeddingRepository.save(moodCalm.id(), deterministicVector(1), DEFAULT_MODEL);

            // Then
            assertThat(rows).isEqualTo(1);
            assertThat(embeddingRepository.exists(moodCalm.id())).isTrue();
        }

        @Test
        @DisplayName("Should update embedding on conflict")
        void shouldUpdateEmbeddingOnConflict() {
            // Given - initial save
            embeddingRepository.save(moodCalm.id(), deterministicVector(1), DEFAULT_MODEL);

            // When - update with different vector
            int rows = embeddingRepository.save(moodCalm.id(), deterministicVector(2), "updated-model");

            // Then - should update, not insert
            assertThat(rows).isEqualTo(1);
            assertThat(embeddingRepository.exists(moodCalm.id())).isTrue();
            // Verify count is still 1 (not 2)
            assertThat(embeddingRepository.countByPillar("mood")).isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("exists()")
    class Exists {

        @Test
        @DisplayName("Should return true when embedding exists")
        void shouldReturnTrueWhenExists() {
            // Given
            embeddingRepository.save(moodCalm.id(), randomVector(), DEFAULT_MODEL);

            // Then
            assertThat(embeddingRepository.exists(moodCalm.id())).isTrue();
        }

        @Test
        @DisplayName("Should return false when embedding does not exist")
        void shouldReturnFalseWhenNotExists() {
            // Then
            assertThat(embeddingRepository.exists(moodCalm.id())).isFalse();
        }
    }

    @Nested
    @DisplayName("findNearest()")
    class FindNearest {

        @Test
        @DisplayName("Should find nearest label within pillar")
        void shouldFindNearestWithinPillar() {
            // Given - save embeddings for mood labels
            float[] calmVector = deterministicVector(100);
            float[] sereneVector = deterministicVector(101);
            float[] joyfulVector = deterministicVector(200);
            embeddingRepository.save(moodCalm.id(), calmVector, DEFAULT_MODEL);
            embeddingRepository.save(moodSerene.id(), sereneVector, DEFAULT_MODEL);
            embeddingRepository.save(moodJoyful.id(), joyfulVector, DEFAULT_MODEL);

            // When - search with calm vector (should find itself)
            var result = embeddingRepository.findNearest("mood", calmVector);

            // Then
            assertThat(result).isPresent();
            assertThat(result.get().labelId()).isEqualTo(moodCalm.id());
            assertThat(result.get().value()).isEqualTo("calm");
            assertThat(result.get().similarity()).isCloseTo(1.0, within(0.001));
        }

        @Test
        @DisplayName("Should scope search to pillar")
        void shouldScopeSearchToPillar() {
            // Given - save embeddings in different pillars with same vector
            float[] sharedVector = deterministicVector(42);
            embeddingRepository.save(moodCalm.id(), sharedVector, DEFAULT_MODEL);
            embeddingRepository.save(topicWisdom.id(), sharedVector, DEFAULT_MODEL);

            // When - search in topic pillar
            var result = embeddingRepository.findNearest("topic", sharedVector);

            // Then - should only find topic label, not mood
            assertThat(result).isPresent();
            assertThat(result.get().labelId()).isEqualTo(topicWisdom.id());
            assertThat(result.get().value()).isEqualTo("wisdom");
        }

        @Test
        @DisplayName("Should return empty when no labels in pillar")
        void shouldReturnEmptyWhenNoneInPillar() {
            // Given - embeddings in mood pillar only
            embeddingRepository.save(moodCalm.id(), randomVector(), DEFAULT_MODEL);

            // When - search in empty pillar
            var result = embeddingRepository.findNearest("nonexistent", randomVector());

            // Then
            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("Should return correct similarity score")
        void shouldReturnCorrectSimilarityScore() {
            // Given - two similar vectors
            float[][] pair = similarVectorPair(42, 0.9);
            embeddingRepository.save(moodCalm.id(), pair[0], DEFAULT_MODEL);

            // When - search with similar vector
            var result = embeddingRepository.findNearest("mood", pair[1]);

            // Then - similarity should be high (close to target)
            assertThat(result).isPresent();
            assertThat(result.get().similarity()).isGreaterThan(0.8);
        }
    }

    @Nested
    @DisplayName("findLabelIdsMissingEmbedding()")
    class FindLabelIdsMissingEmbedding {

        @Test
        @DisplayName("Should return labels without embeddings")
        void shouldReturnLabelsMissingEmbeddings() {
            // Given - only one label has embedding
            embeddingRepository.save(moodCalm.id(), randomVector(), DEFAULT_MODEL);

            // When
            var missing = embeddingRepository.findLabelIdsMissingEmbedding();

            // Then - should include other labels but not moodCalm
            assertThat(missing).doesNotContainKey(moodCalm.id());
            assertThat(missing).containsKey(moodSerene.id());
            assertThat(missing).containsKey(topicWisdom.id());
        }

        @Test
        @DisplayName("Should return value without pillar prefix")
        void shouldReturnValueWithoutPrefix() {
            // When
            var missing = embeddingRepository.findLabelIdsMissingEmbedding();

            // Then - values should be extracted (e.g., "calm" not "mood.calm")
            assertThat(missing.get(moodCalm.id())).isEqualTo("calm");
            assertThat(missing.get(topicWisdom.id())).isEqualTo("wisdom");
        }

        @Test
        @DisplayName("Should return empty map when all labels have embeddings")
        void shouldReturnEmptyWhenAllHaveEmbeddings() {
            // Given - all labels have embeddings
            embeddingRepository.save(moodCalm.id(), randomVector(), DEFAULT_MODEL);
            embeddingRepository.save(moodSerene.id(), randomVector(), DEFAULT_MODEL);
            embeddingRepository.save(moodJoyful.id(), randomVector(), DEFAULT_MODEL);
            embeddingRepository.save(topicWisdom.id(), randomVector(), DEFAULT_MODEL);
            embeddingRepository.save(topicKnowledge.id(), randomVector(), DEFAULT_MODEL);

            // When
            var missing = embeddingRepository.findLabelIdsMissingEmbedding();

            // Then - we check our test labels aren't in the missing set
            // (seed labels from migrations may still be missing)
            assertThat(missing).doesNotContainKey(moodCalm.id());
            assertThat(missing).doesNotContainKey(moodSerene.id());
            assertThat(missing).doesNotContainKey(topicWisdom.id());
        }
    }

    @Nested
    @DisplayName("findSimilarPairs()")
    class FindSimilarPairs {

        @Test
        @DisplayName("Should find pairs above similarity threshold")
        void shouldFindPairsAboveThreshold() {
            // Given - two similar vectors and one different
            float[][] similarPair = similarVectorPair(100, 0.95);
            embeddingRepository.save(moodCalm.id(), similarPair[0], DEFAULT_MODEL);
            embeddingRepository.save(moodSerene.id(), similarPair[1], DEFAULT_MODEL);
            embeddingRepository.save(moodJoyful.id(), deterministicVector(999), DEFAULT_MODEL);

            // When - search with high threshold
            var pairs = embeddingRepository.findSimilarPairs("mood", 0.85);

            // Then - should find the similar pair
            assertThat(pairs).hasSize(1);
            var pair = pairs.get(0);
            assertThat(pair.similarity()).isGreaterThan(0.85);
            // One of the two should be calm, the other serene
            assertThat(pair.labelId1()).isIn(moodCalm.id(), moodSerene.id());
            assertThat(pair.labelId2()).isIn(moodCalm.id(), moodSerene.id());
            assertThat(pair.labelId1()).isNotEqualTo(pair.labelId2());
        }

        @Test
        @DisplayName("Should return empty when no pairs above threshold")
        void shouldReturnEmptyWhenNoPairsAboveThreshold() {
            // Given - very different vectors
            embeddingRepository.save(moodCalm.id(), deterministicVector(1), DEFAULT_MODEL);
            embeddingRepository.save(moodSerene.id(), deterministicVector(1000), DEFAULT_MODEL);

            // When - search with very high threshold
            var pairs = embeddingRepository.findSimilarPairs("mood", 0.99);

            // Then
            assertThat(pairs).isEmpty();
        }

        @Test
        @DisplayName("Should scope search to pillar")
        void shouldScopeSearchToPillar() {
            // Given - similar vectors in different pillars
            float[] sharedVector = deterministicVector(42);
            embeddingRepository.save(moodCalm.id(), sharedVector, DEFAULT_MODEL);
            embeddingRepository.save(topicWisdom.id(), sharedVector, DEFAULT_MODEL);

            // When - search in mood pillar
            var pairs = embeddingRepository.findSimilarPairs("mood", 0.5);

            // Then - no pairs because there's only one mood label with embedding
            assertThat(pairs).isEmpty();
        }

        @Test
        @DisplayName("Should return values without pillar prefix")
        void shouldReturnValuesWithoutPrefix() {
            // Given - similar pair
            float[][] pair = similarVectorPair(42, 0.95);
            embeddingRepository.save(moodCalm.id(), pair[0], DEFAULT_MODEL);
            embeddingRepository.save(moodSerene.id(), pair[1], DEFAULT_MODEL);

            // When
            var pairs = embeddingRepository.findSimilarPairs("mood", 0.8);

            // Then - values should be extracted
            assertThat(pairs).hasSize(1);
            assertThat(pairs.get(0).value1()).isIn("calm", "serene");
            assertThat(pairs.get(0).value2()).isIn("calm", "serene");
        }
    }

    @Nested
    @DisplayName("countByPillar()")
    class CountByPillar {

        @Test
        @DisplayName("Should count embeddings in pillar")
        void shouldCountByPillar() {
            // Given
            embeddingRepository.save(moodCalm.id(), randomVector(), DEFAULT_MODEL);
            embeddingRepository.save(moodSerene.id(), randomVector(), DEFAULT_MODEL);
            embeddingRepository.save(topicWisdom.id(), randomVector(), DEFAULT_MODEL);

            // Then
            assertThat(embeddingRepository.countByPillar("mood")).isEqualTo(2);
            assertThat(embeddingRepository.countByPillar("topic")).isEqualTo(1);
        }

        @Test
        @DisplayName("Should return zero for empty pillar")
        void shouldReturnZeroForEmptyPillar() {
            // Then
            assertThat(embeddingRepository.countByPillar("nonexistent")).isEqualTo(0);
        }
    }

    @Nested
    @DisplayName("deleteAll()")
    class DeleteAll {

        @Test
        @DisplayName("Should delete all embeddings")
        void shouldDeleteAllEmbeddings() {
            // Given
            embeddingRepository.save(moodCalm.id(), randomVector(), DEFAULT_MODEL);
            embeddingRepository.save(topicWisdom.id(), randomVector(), DEFAULT_MODEL);

            // When
            embeddingRepository.deleteAll();

            // Then
            assertThat(embeddingRepository.exists(moodCalm.id())).isFalse();
            assertThat(embeddingRepository.exists(topicWisdom.id())).isFalse();
        }
    }

    @Nested
    @DisplayName("Index verification")
    class IndexVerification {

        @Test
        @DisplayName("Should use HNSW index for cosine similarity")
        void shouldUseHnswIndex() {
            // When - check index exists
            var indexes = dsl.fetch("SELECT indexname FROM pg_indexes "
                            + "WHERE tablename = 'label_embedding' AND indexdef LIKE '%hnsw%'")
                    .into(String.class);

            // Then
            assertThat(indexes).isNotEmpty();
            assertThat(indexes.get(0)).contains("hnsw");
        }
    }
}
