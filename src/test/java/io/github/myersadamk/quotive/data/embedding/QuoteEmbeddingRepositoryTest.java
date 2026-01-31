package io.github.myersadamk.quotive.data.embedding;

import static io.github.myersadamk.quotive.data.entity.QuoteEmbeddingTestBuilder.*;
import static io.github.myersadamk.quotive.data.entity.QuoteTestBuilder.*;
import static io.github.myersadamk.quotive.data.query.EmbeddingSearchQueryTestBuilder.*;
import static io.github.myersadamk.quotive.domain.data.jooq.tables.QuoteEmbedding.QUOTE_EMBEDDING;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.repository.QuoteEmbeddingRepository;
import io.github.myersadamk.quotive.data.repository.QuoteRepository;
import io.github.myersadamk.quotive.domain.quote.QuoteDeduplicationService;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import io.github.myersadamk.quotive.test.DataJooqTest;
import java.util.List;
import java.util.UUID;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

/**
 * Integration tests for QuoteEmbeddingRepository verifying vector storage
 * and similarity search using pgvector.
 *
 * <p>Tests reference operations from SCHEMA_FEATURE_SPEC.md section 4 & 5
 * <p>Uses 1024-dimensional vectors (mxbai-embed-large)
 * <p>Uses test builders for fluent test metadata construction
 */
@DataJooqTest
@DisplayName("QuoteEmbeddingRepository Integration Tests")
@Import({QuoteEmbeddingRepository.class, QuoteRepository.class, QuoteDeduplicationService.class})
class QuoteEmbeddingRepositoryTest {
    @Autowired
    private QuoteEmbeddingRepository embeddingRepository;

    @Autowired
    private QuoteRepository quoteRepository;

    @Autowired
    private DSLContext dsl;

    private Entity<UUID, Quote> quoteEntity1;
    private Entity<UUID, Quote> quoteEntity2;
    private Entity<UUID, Quote> quoteEntity3;

    @BeforeEach
    void setUp() {
        // Note: @Transactional on DataIntegrationTest handles cleanup via rollback
        quoteEntity1 = quoteRepository.save(aQuoteByRumi().build());
        quoteEntity2 = quoteRepository.save(aQuote().text("The only way to do great work is to love what you do.")
                .authorName("Steve Jobs")
                .build());
        quoteEntity3 = quoteRepository.save(aQuote().text("In the middle of difficulty lies opportunity.")
                .authorName("Einstein")
                .build());
    }

    @Test
    @DisplayName("Should upsert embedding for quote")
    void shouldUpsertEmbedding() {
        // When
        int rows = embeddingRepository.save(anEmbedding(quoteEntity1.id()).build());
        // Then
        assertThat(rows).isEqualTo(1);
        long count = dsl.selectCount()
                .from(QUOTE_EMBEDDING)
                .where(QUOTE_EMBEDDING.QUOTE_ID.eq(quoteEntity1.id()))
                .fetchOne(0, long.class);
        assertThat(count).isEqualTo(1);
    }

    @Test
    @DisplayName("Should update existing embedding on conflict")
    void shouldUpdateExistingEmbedding() {
        // When - insert then update
        embeddingRepository.save(anEmbedding(quoteEntity1.id())
                .embedding(deterministicVector(DEFAULT_DIM, 1))
                .build());
        int rows = embeddingRepository.save(anEmbedding(quoteEntity1.id())
                .embedding(deterministicVector(DEFAULT_DIM, 2))
                .build());
        // Then - should update (not insert new)
        assertThat(rows).isEqualTo(1);
        long count = dsl.selectCount()
                .from(QUOTE_EMBEDDING)
                .where(QUOTE_EMBEDDING.QUOTE_ID.eq(quoteEntity1.id()))
                .fetchOne(0, long.class);
        assertThat(count).isEqualTo(1);
    }

    @Test
    @DisplayName("Should perform cosine similarity search")
    void shouldPerformCosineSimilaritySearch() {
        // Given - store embeddings
        List<Float> vec1 = deterministicVector(DEFAULT_DIM, 1);
        List<Float> vec2 = deterministicVector(DEFAULT_DIM, 2);
        List<Float> vec3 = deterministicVector(DEFAULT_DIM, 3);
        embeddingRepository.save(anEmbedding(quoteEntity1.id()).embedding(vec1).build());
        embeddingRepository.save(anEmbedding(quoteEntity2.id()).embedding(vec2).build());
        embeddingRepository.save(anEmbedding(quoteEntity3.id()).embedding(vec3).build());
        // When - search with query similar to vec1
        List<UUID> results = embeddingRepository.search(
                aSearchQuery().queryVector(vec1).limit(3).build());
        // Then - vec1 should be most similar to itself
        assertThat(results).hasSize(3);
        assertThat(results).containsExactlyInAnyOrder(quoteEntity1.id(), quoteEntity2.id(), quoteEntity3.id());
    }

    @Test
    @DisplayName("Should limit search results")
    void shouldLimitSearchResults() {
        // Given
        List<Float> vec = randomVector(DEFAULT_DIM);
        embeddingRepository.save(anEmbedding(quoteEntity1.id()).embedding(vec).build());
        embeddingRepository.save(anEmbedding(quoteEntity2.id()).embedding(vec).build());
        embeddingRepository.save(anEmbedding(quoteEntity3.id()).embedding(vec).build());
        // When - limit to 2
        List<UUID> results = embeddingRepository.search(
                aSearchQuery().queryVector(vec).limit(2).build());
        // Then
        assertThat(results).hasSize(2);
    }

    @Test
    @DisplayName("Should filter by model in search")
    void shouldFilterByModelInSearch() {
        // Given - different models
        List<Float> vec = randomVector(DEFAULT_DIM);
        embeddingRepository.save(anEmbeddingWithModel(quoteEntity1.id(), "model-v1", "2024")
                .embedding(vec)
                .build());
        embeddingRepository.save(anEmbeddingWithModel(quoteEntity2.id(), "model-v2", "2025")
                .embedding(vec)
                .build());
        embeddingRepository.save(anEmbeddingWithModel(quoteEntity3.id(), "model-v1", "2024")
                .embedding(vec)
                .build());
        // When - search only model-v1
        List<UUID> results = embeddingRepository.search(
                aSearchQueryWithModel("model-v1", "2024").queryVector(vec).build());
        // Then - only model-v1 results
        assertThat(results).hasSize(2);
        assertThat(results).containsExactlyInAnyOrder(quoteEntity1.id(), quoteEntity3.id());
    }

    @Test
    @DisplayName("Should support 1024-dim vectors")
    void shouldSupport1024DimVectors() {
        // When
        int rows = embeddingRepository.save(
                anEmbedding(quoteEntity1.id()).dim(DEFAULT_DIM).build());
        // Then
        assertThat(rows).isEqualTo(1);
        Integer dim = dsl.select(QUOTE_EMBEDDING.DIM)
                .from(QUOTE_EMBEDDING)
                .where(QUOTE_EMBEDDING.QUOTE_ID.eq(quoteEntity1.id()))
                .fetchOne(QUOTE_EMBEDDING.DIM);
        assertThat(dim).isEqualTo(DEFAULT_DIM);
    }

    @Test
    @DisplayName("Should use HNSW index")
    void shouldUseHnswIndex() {
        // When - check index exists
        List<String> indexes = dsl.fetch(
                        "SELECT indexname FROM pg_indexes WHERE tablename = 'quote_embedding' AND indexdef LIKE '%hnsw%'")
                .into(String.class);
        // Then
        assertThat(indexes).isNotEmpty();
        assertThat(indexes.get(0)).contains("hnsw");
    }

    @Test
    @DisplayName("Should handle multiple model versions")
    void shouldHandleMultipleModelVersions() {
        // When - same quote, different model versions
        List<Float> vec1 = deterministicVector(DEFAULT_DIM, 1);
        List<Float> vec2 = deterministicVector(DEFAULT_DIM, 2);
        embeddingRepository.save(anEmbeddingWithModel(quoteEntity1.id(), "model-v1", "2024")
                .embedding(vec1)
                .build());
        embeddingRepository.save(anEmbeddingWithModel(quoteEntity1.id(), "model-v2", "2025")
                .embedding(vec2)
                .build());
        // Then - both should exist
        long count = dsl.selectCount()
                .from(QUOTE_EMBEDDING)
                .where(QUOTE_EMBEDDING.QUOTE_ID.eq(quoteEntity1.id()))
                .fetchOne(0, long.class);
        assertThat(count).isEqualTo(2);
    }

    @Test
    @DisplayName("Should cascade delete quote")
    void shouldCascadeDeleteQuote() {
        // Given
        embeddingRepository.save(anEmbedding(quoteEntity1.id()).build());
        // When - delete quote (using jOOQ)
        dsl.deleteFrom(io.github.myersadamk.quotive.domain.data.jooq.tables.Quote.QUOTE)
                .where(io.github.myersadamk.quotive.domain.data.jooq.tables.Quote.QUOTE.ID.eq(quoteEntity1.id()))
                .execute();
        // Then - embedding should be deleted due to CASCADE
        long count = dsl.selectCount()
                .from(QUOTE_EMBEDDING)
                .where(QUOTE_EMBEDDING.QUOTE_ID.eq(quoteEntity1.id()))
                .fetchOne(0, long.class);
        assertThat(count).isEqualTo(0);
    }

    @Test
    @DisplayName("Should verify semantic search query from metadata")
    void shouldVerifySemanticSearchQueryFromSpec() {
        // Given
        List<Float> vec = randomVector(DEFAULT_DIM);
        embeddingRepository.save(anEmbedding(quoteEntity1.id()).embedding(vec).build());
        embeddingRepository.save(anEmbedding(quoteEntity2.id()).embedding(vec).build());
        // When - execute query from SCHEMA_FEATURE_SPEC.md
        List<UUID> results =
                embeddingRepository.search(aSearchQuery().queryVector(vec).build());
        // Then
        assertThat(results).isNotEmpty();
        assertThat(results).hasSize(2);
    }

    @Test
    @DisplayName("Should find embedding by quote ID and model")
    void shouldFindEmbeddingByQuoteIdAndModel() {
        // Given
        List<Float> vec = deterministicVector(DEFAULT_DIM, 42);
        embeddingRepository.save(anEmbeddingWithModel(quoteEntity1.id(), "mxbai-embed-large", "v1")
                .embedding(vec)
                .dim(DEFAULT_DIM)
                .build());

        // When
        var result = embeddingRepository.findByQuoteId(quoteEntity1.id(), "mxbai-embed-large", "v1");

        // Then
        assertThat(result).isPresent();
        assertThat(result.get().quoteId()).isEqualTo(quoteEntity1.id());
        assertThat(result.get().modelName()).isEqualTo("mxbai-embed-large");
        assertThat(result.get().embedding()).hasSize(DEFAULT_DIM);
    }

    @Test
    @DisplayName("Should return empty when no embedding exists")
    void shouldReturnEmptyWhenNoEmbeddingExists() {
        // When
        var result = embeddingRepository.findByQuoteId(quoteEntity1.id(), "mxbai-embed-large", "v1");

        // Then
        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("Should save multiple embeddings in batch")
    void shouldSaveMultipleEmbeddingsInBatch() {
        // Given
        var embeddings = List.of(
                anEmbedding(quoteEntity1.id())
                        .dim(DEFAULT_DIM)
                        .embedding(deterministicVector(DEFAULT_DIM, 1))
                        .build(),
                anEmbedding(quoteEntity2.id())
                        .dim(DEFAULT_DIM)
                        .embedding(deterministicVector(DEFAULT_DIM, 2))
                        .build(),
                anEmbedding(quoteEntity3.id())
                        .dim(DEFAULT_DIM)
                        .embedding(deterministicVector(DEFAULT_DIM, 3))
                        .build());

        // When
        int saved = embeddingRepository.saveAll(embeddings);

        // Then
        assertThat(saved).isEqualTo(3);
        long count = dsl.selectCount().from(QUOTE_EMBEDDING).fetchOne(0, long.class);
        assertThat(count).isEqualTo(3);
    }
}
