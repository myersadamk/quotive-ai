package io.github.myersadamk.quotive.data.quote;

import static io.github.myersadamk.quotive.data.entity.QuoteEmbeddingTestBuilder.DEFAULT_DIM;
import static io.github.myersadamk.quotive.data.entity.QuoteEmbeddingTestBuilder.anEmbeddingWithModel;
import static io.github.myersadamk.quotive.data.entity.QuoteEmbeddingTestBuilder.deterministicVector;
import static io.github.myersadamk.quotive.data.entity.QuoteTestBuilder.aQuote;
import static io.github.myersadamk.quotive.data.entity.QuoteTestBuilder.aQuoteByRumi;
import static io.github.myersadamk.quotive.data.entity.QuoteTestBuilder.aQuoteWithSource;
import static io.github.myersadamk.quotive.domain.data.jooq.tables.Quote.QUOTE;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.repository.LabelAssessmentRepository;
import io.github.myersadamk.quotive.data.repository.LabelRepository;
import io.github.myersadamk.quotive.data.repository.QuoteEmbeddingRepository;
import io.github.myersadamk.quotive.data.repository.QuoteRepository;
import io.github.myersadamk.quotive.domain.label.model.Label;
import io.github.myersadamk.quotive.domain.quote.QuoteDeduplicationService;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import io.github.myersadamk.quotive.domain.quote.model.QuoteAndLabelEdge;
import io.github.myersadamk.quotive.test.DataJooqTest;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jooq.DSLContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

/**
 * Integration tests for QuoteRepository verifying CRUD operations
 * against real PostgreSQL with Flyway migrations.
 *
 * <p>Tests reference operations from SCHEMA_FEATURE_SPEC.md
 * <p>Uses QuoteInputTestBuilder for fluent test metadata construction
 */
@DataJooqTest
@DisplayName("QuoteRepository Integration Tests")
@Import({
    QuoteRepository.class,
    QuoteEmbeddingRepository.class,
    QuoteDeduplicationService.class,
    LabelRepository.class,
    LabelAssessmentRepository.class
})
class QuoteRepositoryTest {

    @Autowired
    private QuoteRepository quoteRepository;

    @Autowired
    private DSLContext dsl;

    @Test
    @DisplayName("Should insert quote and return complete entity")
    void shouldInsertQuoteAndReturnId() {
        // When
        Entity<UUID, Quote> entity = quoteRepository.save(aQuoteByRumi().build());

        // Then - verify database-generated fields
        assertThat(entity.id()).isNotNull();
        assertThat(entity.createdAt()).isNotNull();
        assertThat(entity.updatedAt()).isNotNull();

        // Verify data matches what we sent
        assertThat(entity.data().text()).isEqualTo("What you seek is seeking you.");
        assertThat(entity.data().authorName()).isEqualTo("Rumi");
        assertThat(entity.data().lang()).isEqualTo("en");
    }

    @Test
    @DisplayName("Should handle duplicate quotes via SHA-256 hash (deduplication)")
    void shouldDeduplicateQuotesViaSha256() {
        // Given
        Quote quoteContent = aQuoteWithSource().build();
        long countBefore = quoteRepository.count();

        // When - insert same quote twice
        Entity<UUID, Quote> entity1 = quoteRepository.save(quoteContent);
        Entity<UUID, Quote> entity2 = quoteRepository.save(quoteContent);

        // Then - should update existing, returning same ID
        assertThat(entity1.id()).isEqualTo(entity2.id());

        long countAfter = quoteRepository.count();
        assertThat(countAfter - countBefore).isEqualTo(1); // Only one new quote added despite two saves
    }

    @Test
    @DisplayName("Should find quote by ID")
    void shouldFindQuoteById() {
        // Given
        Entity<UUID, Quote> idEntity =
                quoteRepository.save(aQuote().text("The only way to do great work is to love what you do.")
                        .authorName("Steve Jobs")
                        .build());

        // When
        Optional<Entity<UUID, Quote>> found = quoteRepository.findById(idEntity.id());

        // Then
        assertThat(found).isPresent();
        assertThat(found.get().id()).isEqualTo(idEntity.id());
        assertThat(found.get().data().text()).contains("great work");
    }

    @Test
    @DisplayName("Should find quote by text SHA-256")
    void shouldFindQuoteBySha256() {
        // Given
        String text = "In the middle of difficulty lies opportunity.";
        Entity<UUID, Quote> idEntity = quoteRepository.save(
                aQuote().text(text).authorName("Albert Einstein").build());

        // Compute SHA-256 hash using jOOQ
        String sha256 = dsl.fetchOne("SELECT encode(digest(lower(btrim(?)), 'sha256'), 'hex')", text)
                .into(String.class);

        // When
        Optional<Entity<UUID, Quote>> found = quoteRepository.findByTextSha256(sha256);

        // Then
        assertThat(found).isPresent();
        assertThat(found.get().data().text()).isEqualTo(text);
    }

    @Test
    @DisplayName("Should list active quotes with pagination")
    void shouldListActiveQuotes() {
        // Given
        quoteRepository.save(aQuote().text("Quote 1").authorName("Author 1").build());
        quoteRepository.save(aQuote().text("Quote 2").authorName("Author 2").build());
        quoteRepository.save(aQuote().text("Quote 3").authorName("Author 3").build());

        // When
        List<Entity<UUID, Quote>> quotes = quoteRepository.findAll();

        // Then
        assertThat(quotes).hasSize(3);
    }

    @Test
    @DisplayName("Should count total and active quotes")
    void shouldCountQuotes() {
        // Given
        long totalBefore = quoteRepository.count();
        long activeBefore = quoteRepository.countActive();

        Entity<UUID, Quote> id1Entity =
                quoteRepository.save(aQuote().text("Active quote").build());
        Entity<UUID, Quote> id2Entity =
                quoteRepository.save(aQuote().text("Inactive quote").build());

        // Mark one as inactive using jOOQ
        dsl.update(QUOTE)
                .set(QUOTE.IS_ACTIVE, false)
                .where(QUOTE.ID.eq(id2Entity.id()))
                .execute();

        // When
        long totalAfter = quoteRepository.count();
        long activeAfter = quoteRepository.countActive();

        // Then - 2 new quotes added, only 1 is active
        assertThat(totalAfter - totalBefore).isEqualTo(2);
        assertThat(activeAfter - activeBefore).isEqualTo(1);
    }

    @Test
    @DisplayName("Should preserve timestamps on insert")
    void shouldPreserveTimestamps() {
        // When
        Entity<UUID, Quote> idEntity = quoteRepository.save(aQuote().build());

        // Then
        Optional<Entity<UUID, Quote>> quote = quoteRepository.findById(idEntity.id());
        assertThat(quote).isPresent();
        assertThat(quote.get().createdAt()).isNotNull();
        assertThat(quote.get().updatedAt()).isNotNull();
        assertThat(quote.get().createdAt()).isEqualTo(quote.get().updatedAt());
    }

    @Test
    @DisplayName("Should handle quotes with source metadata")
    void shouldHandleSourceMetadata() {
        // When
        Entity<UUID, Quote> idEntity = quoteRepository.save(aQuoteWithSource().build());

        // Then
        Optional<Entity<UUID, Quote>> quote = quoteRepository.findById(idEntity.id());
        assertThat(quote).isPresent();
        assertThat(quote.get().data().sourceTitle()).isEqualTo("The Principles of Psychology");
        assertThat(quote.get().data().sourceYear()).isEqualTo(1890);
    }

    @Nested
    @DisplayName("findUnembeddedQuotes")
    class FindUnembeddedQuotes {

        @Autowired
        QuoteEmbeddingRepository embeddingRepository;

        @Test
        @DisplayName("Should find quotes without embeddings for given model")
        void shouldFindQuotesWithoutEmbeddings() {
            // Given - 3 quotes, only 1 has embedding
            var quote1 = quoteRepository.save(aQuote().text("Quote one").build());
            var quote2 = quoteRepository.save(aQuote().text("Quote two").build());
            var quote3 = quoteRepository.save(aQuote().text("Quote three").build());

            embeddingRepository.save(anEmbeddingWithModel(quote1.id(), "mxbai-embed-large", "v1")
                    .dim(DEFAULT_DIM)
                    .embedding(deterministicVector(DEFAULT_DIM, 1))
                    .build());

            // When
            var results = quoteRepository.findUnembeddedQuotes("mxbai-embed-large", "v1", 10);

            // Then - should return quote2 and quote3
            assertThat(results).hasSize(2);
            var ids = results.stream().map(Entity::id).toList();
            assertThat(ids).containsExactlyInAnyOrder(quote2.id(), quote3.id());
        }

        @Test
        @DisplayName("Should respect limit parameter")
        void shouldRespectLimit() {
            // Given - 3 quotes, none have embeddings
            quoteRepository.save(aQuote().text("Quote one").build());
            quoteRepository.save(aQuote().text("Quote two").build());
            quoteRepository.save(aQuote().text("Quote three").build());

            // When
            var results = quoteRepository.findUnembeddedQuotes("mxbai-embed-large", "v1", 2);

            // Then
            assertThat(results).hasSize(2);
        }

        @Test
        @DisplayName("Should return empty when all quotes have embeddings")
        void shouldReturnEmptyWhenAllHaveEmbeddings() {
            // Given
            var quote1 = quoteRepository.save(aQuote().text("Quote one").build());
            embeddingRepository.save(anEmbeddingWithModel(quote1.id(), "mxbai-embed-large", "v1")
                    .dim(DEFAULT_DIM)
                    .embedding(deterministicVector(DEFAULT_DIM, 1))
                    .build());

            // When
            var results = quoteRepository.findUnembeddedQuotes("mxbai-embed-large", "v1", 10);

            // Then
            assertThat(results).isEmpty();
        }
    }

    @Nested
    @DisplayName("insertBatch")
    class InsertBatch {

        @Test
        @DisplayName("should insert multiple quotes in single operation")
        void shouldInsertMultipleQuotesInSingleOperation() {
            // Given
            var quotes = List.of(
                    Quote.builder().text("Quote 1").authorName("Author 1").build(),
                    Quote.builder().text("Quote 2").authorName("Author 2").build(),
                    Quote.builder().text("Quote 3").authorName("Author 3").build());

            // When
            var entities = quoteRepository.insertBatch(quotes);

            // Then
            assertThat(entities).hasSize(3);
            assertThat(entities).allMatch(e -> e.id() != null);
            assertThat(quoteRepository.count()).isEqualTo(3);
        }

        @Test
        @DisplayName("should return entities with generated fields")
        void shouldReturnEntitiesWithGeneratedFields() {
            // Given
            var quote = Quote.builder().text("Test quote").authorName("Author").build();

            // When
            var entities = quoteRepository.insertBatch(List.of(quote));

            // Then
            var entity = entities.get(0);
            assertThat(entity.id()).isNotNull();
            assertThat(entity.metadata().createdAt()).isNotNull();
            assertThat(entity.metadata().updatedAt()).isNotNull();
        }

        @Test
        @DisplayName("should return empty list for empty input")
        void shouldReturnEmptyListForEmptyInput() {
            // When
            var entities = quoteRepository.insertBatch(List.of());

            // Then
            assertThat(entities).isEmpty();
        }

        @Test
        @DisplayName("should preserve all quote fields")
        void shouldPreserveAllQuoteFields() {
            // Given
            var quote = Quote.builder()
                    .text("Test quote with source")
                    .authorName("Test Author")
                    .sourceTitle("Test Book")
                    .sourceYear(2024)
                    .lang("fr")
                    .build();

            // When
            var entities = quoteRepository.insertBatch(List.of(quote));

            // Then
            var entity = entities.get(0);
            assertThat(entity.data().text()).isEqualTo("Test quote with source");
            assertThat(entity.data().authorName()).isEqualTo("Test Author");
            assertThat(entity.data().sourceTitle()).isEqualTo("Test Book");
            assertThat(entity.data().sourceYear()).isEqualTo(2024);
            assertThat(entity.data().lang()).isEqualTo("fr");
        }

        @Test
        @DisplayName("should skip duplicates gracefully without throwing")
        void shouldSkipDuplicatesGracefully() {
            // Given - an existing quote
            var existing = quoteRepository.save(
                    Quote.builder().text("Already exists").authorName("Author").build());

            // When - batch insert with duplicates mixed in
            var batch = List.of(
                    Quote.builder().text("Already exists").authorName("Author").build(), // duplicate
                    Quote.builder().text("New quote 1").authorName("Author").build(),
                    Quote.builder().text("Already exists").authorName("Author").build(), // duplicate again
                    Quote.builder().text("New quote 2").authorName("Author").build());
            var entities = quoteRepository.insertBatch(batch);

            // Then - only new quotes are returned, duplicates silently skipped
            assertThat(entities).hasSize(2);
            assertThat(entities).allMatch(e -> !e.data().text().equals("Already exists"));

            // Total in DB should be 3 (1 existing + 2 new)
            assertThat(quoteRepository.count()).isEqualTo(3);
        }
    }

    @Nested
    @DisplayName("upsertBatch")
    class UpsertBatch {

        @Test
        @DisplayName("should skip duplicates and insert new quotes")
        void shouldSkipDuplicatesAndInsertNew() {
            // Given: One existing quote
            var existing = quoteRepository.save(
                    Quote.builder().text("Existing quote").authorName("Author").build());

            // And: A batch with the existing quote and two new ones
            var batch = List.of(
                    Quote.builder().text("Existing quote").authorName("Author").build(), // duplicate
                    Quote.builder().text("New quote 1").authorName("Author").build(),
                    Quote.builder().text("New quote 2").authorName("Author").build());

            // When
            var results = quoteRepository.upsert(batch);

            // Then: Should return 3 entities (1 existing + 2 new)
            assertThat(results).hasSize(3);
            // Total in DB should be 3 (not 4)
            assertThat(quoteRepository.count()).isEqualTo(3);
        }

        @Test
        @DisplayName("should return existing entities for duplicates")
        void shouldReturnExistingEntitiesForDuplicates() {
            // Given: Existing quote
            var existing = quoteRepository.save(
                    Quote.builder().text("Existing").authorName("Author").build());

            // When: Upsert same quote
            var results = quoteRepository.upsert(List.of(
                    Quote.builder().text("Existing").authorName("Author").build()));

            // Then: Should return the existing entity
            assertThat(results).hasSize(1);
            assertThat(results.get(0).id()).isEqualTo(existing.id());
        }

        @Test
        @DisplayName("should handle empty batch")
        void shouldHandleEmptyBatch() {
            // When
            var results = quoteRepository.upsert(List.of());

            // Then
            assertThat(results).isEmpty();
        }

        @Test
        @DisplayName("should handle batch with all duplicates")
        void shouldHandleBatchWithAllDuplicates() {
            // Given: Two existing quotes
            var existing1 = quoteRepository.save(
                    Quote.builder().text("Quote 1").authorName("Author").build());
            var existing2 = quoteRepository.save(
                    Quote.builder().text("Quote 2").authorName("Author").build());

            // When: Upsert batch with both
            var results = quoteRepository.upsert(List.of(
                    Quote.builder().text("Quote 1").authorName("Author").build(),
                    Quote.builder().text("Quote 2").authorName("Author").build()));

            // Then: Should return existing entities, no new inserts
            assertThat(results).hasSize(2);
            assertThat(quoteRepository.count()).isEqualTo(2);
            var ids = results.stream().map(Entity::id).toList();
            assertThat(ids).containsExactlyInAnyOrder(existing1.id(), existing2.id());
        }

        @Test
        @DisplayName("should handle batch with all new quotes")
        void shouldHandleBatchWithAllNewQuotes() {
            // When: Upsert batch with all new quotes
            var results = quoteRepository.upsert(List.of(
                    Quote.builder().text("New quote 1").authorName("Author").build(),
                    Quote.builder().text("New quote 2").authorName("Author").build(),
                    Quote.builder().text("New quote 3").authorName("Author").build()));

            // Then: All should be inserted
            assertThat(results).hasSize(3);
            assertThat(quoteRepository.count()).isEqualTo(3);
        }

        @Test
        @DisplayName("should deduplicate within same batch")
        void shouldDeduplicateWithinSameBatch() {
            // When: Upsert batch with duplicates within the same batch
            var results = quoteRepository.upsert(List.of(
                    Quote.builder().text("Same quote").authorName("Author").build(),
                    Quote.builder().text("Same quote").authorName("Author").build(),
                    Quote.builder().text("Different quote").authorName("Author").build()));

            // Then: Only unique quotes should be inserted
            assertThat(results).hasSize(3); // Returns 3 results (same entity for duplicates)
            assertThat(quoteRepository.count()).isEqualTo(2); // Only 2 unique quotes in DB
        }
    }

    @Nested
    @DisplayName("findUnlabeledQuotes")
    class FindUnlabeledQuotes {

        @Autowired
        LabelRepository labelRepository;

        @Autowired
        LabelAssessmentRepository labelAssessmentRepository;

        @Test
        @DisplayName("Should return quotes without labels")
        void shouldReturnQuotesWithoutLabels() {
            // Given: Two quotes, one with labels, one without
            var quoteWithLabel = quoteRepository.save(
                    aQuote().text("Has label").authorName("Author").build());
            var quoteWithoutLabel = quoteRepository.save(
                    aQuote().text("No label").authorName("Author").build());

            // Add label to first quote
            var label = labelRepository.save(Label.builder()
                    .key("test.label")
                    .displayName("Test")
                    .category("test")
                    .build());
            labelAssessmentRepository.save(QuoteAndLabelEdge.builder()
                    .quoteId(quoteWithLabel.id())
                    .labelId(label.id())
                    .modelName("test-model")
                    .modelVersion("v1")
                    .confidence(1.0f)
                    .rationale("test")
                    .build());

            // When
            var unlabeled = quoteRepository.findUnlabeledQuotes(10);

            // Then
            assertThat(unlabeled).hasSize(1);
            assertThat(unlabeled.get(0).id()).isEqualTo(quoteWithoutLabel.id());
        }

        @Test
        @DisplayName("Should respect limit parameter")
        void shouldRespectLimit() {
            // Given: 5 quotes without labels
            for (int i = 0; i < 5; i++) {
                quoteRepository.save(
                        aQuote().text("Quote " + i).authorName("Author").build());
            }

            // When
            var unlabeled = quoteRepository.findUnlabeledQuotes(3);

            // Then
            assertThat(unlabeled).hasSize(3);
        }

        @Test
        @DisplayName("Should return empty when all quotes have labels")
        void shouldReturnEmptyWhenAllHaveLabels() {
            // Given: One quote with label
            var quote = quoteRepository.save(aQuote().text("Classified").build());
            var label = labelRepository.save(Label.builder()
                    .key("mood.calm")
                    .displayName("Calm")
                    .category("mood")
                    .build());
            labelAssessmentRepository.save(QuoteAndLabelEdge.builder()
                    .quoteId(quote.id())
                    .labelId(label.id())
                    .modelName("test-model")
                    .modelVersion("v1")
                    .confidence(0.9f)
                    .rationale("test")
                    .build());

            // When
            var unlabeled = quoteRepository.findUnlabeledQuotes(10);

            // Then
            assertThat(unlabeled).isEmpty();
        }
    }

    @Nested
    @DisplayName("MvpReadyQuotes")
    class MvpReadyQuotes {

        @Test
        @DisplayName("Should find MVP-ready quotes (active and author_name not null)")
        void shouldFindMvpReadyQuotes() {
            // Given - 4 quotes with various states
            var activeWithAuthor = quoteRepository.save(aQuote().text("Active, with author")
                    .authorName("Mark Twain")
                    .build());
            var activeNoAuthor = quoteRepository.save(
                    aQuote().text("Active, no author").authorName(null).build());
            var inactiveWithAuthor = quoteRepository.save(aQuote().text("Inactive, with author")
                    .authorName("Oscar Wilde")
                    .build());
            var inactiveNoAuthor = quoteRepository.save(
                    aQuote().text("Inactive, no author").authorName(null).build());

            // Set up inactive states
            dsl.update(QUOTE)
                    .set(QUOTE.IS_ACTIVE, false)
                    .where(QUOTE.ID.in(inactiveWithAuthor.id(), inactiveNoAuthor.id()))
                    .execute();

            // When - find MVP-ready quotes
            var mvpReady = quoteRepository.findMvpReady(10, 0);

            // Then - only activeWithAuthor should be returned
            assertThat(mvpReady).hasSize(1);
            assertThat(mvpReady.get(0).id()).isEqualTo(activeWithAuthor.id());
        }

        @Test
        @DisplayName("Should respect limit and offset for MVP-ready quotes")
        void shouldRespectLimitAndOffsetForMvpReady() {
            // Given - 5 MVP-ready quotes
            for (int i = 0; i < 5; i++) {
                quoteRepository.save(aQuote().text("MVP Ready " + i)
                        .authorName("Author " + i)
                        .build());
            }

            // When - fetch with limit 2
            var page1 = quoteRepository.findMvpReady(2, 0);
            var page2 = quoteRepository.findMvpReady(2, 2);

            // Then
            assertThat(page1).hasSize(2);
            assertThat(page2).hasSize(2);

            // Pages should have different quotes
            var page1Ids = page1.stream().map(e -> e.id()).toList();
            var page2Ids = page2.stream().map(e -> e.id()).toList();
            assertThat(page1Ids).doesNotContainAnyElementsOf(page2Ids);
        }

        @Test
        @DisplayName("Should update author_name to new value")
        void shouldUpdateAuthorName() {
            // Given - a quote with author name
            var quote = quoteRepository.save(aQuote().text("Test quote")
                    .authorName("Old Author, Some Source")
                    .build());

            // When - update author_name
            quoteRepository.updateAuthorName(quote.id(), "Old Author");

            // Then - verify the author_name is updated
            var updated = quoteRepository.findById(quote.id());
            assertThat(updated).isPresent();
            assertThat(updated.get().data().authorName()).isEqualTo("Old Author");
        }

        @Test
        @DisplayName("Should set author_name to null")
        void shouldSetAuthorNameToNull() {
            // Given - a quote with author name
            var quote = quoteRepository.save(
                    aQuote().text("Test quote").authorName("The Bible").build());

            // When - set author_name to null (no identifiable author)
            quoteRepository.updateAuthorName(quote.id(), null);

            // Then - verify the author_name is null
            var updated = quoteRepository.findById(quote.id());
            assertThat(updated).isPresent();
            assertThat(updated.get().data().authorName()).isNull();

            // And quote should NOT be MVP-ready
            var mvpReady = quoteRepository.findMvpReady(10, 0);
            assertThat(mvpReady).isEmpty();
        }
    }
}
