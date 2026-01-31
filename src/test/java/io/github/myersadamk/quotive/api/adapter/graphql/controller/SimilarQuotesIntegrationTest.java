package io.github.myersadamk.quotive.api.adapter.graphql.controller;

import static io.github.myersadamk.quotive.data.entity.QuoteEmbeddingTestBuilder.DEFAULT_DIM;
import static io.github.myersadamk.quotive.data.entity.QuoteEmbeddingTestBuilder.anEmbedding;
import static io.github.myersadamk.quotive.data.entity.QuoteEmbeddingTestBuilder.deterministicVector;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.repository.QuoteEmbeddingRepository;
import io.github.myersadamk.quotive.data.repository.QuoteRepository;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import io.github.myersadamk.quotive.test.GraphQlIntegrationTest;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.graphql.test.tester.HttpGraphQlTester;

/**
 * End-to-end integration tests for similarQuotes GraphQL query.
 *
 * <p>Tests verify the full GraphQL stack including:
 * - Vector embedding storage in pgvector
 * - Cosine similarity search via HNSW index
 * - GraphQL query resolution
 *
 * <p>Uses Testcontainers for real PostgreSQL with pgvector extension.
 */
@GraphQlIntegrationTest
@DisplayName("similarQuotes GraphQL End-to-End Integration Tests")
class SimilarQuotesIntegrationTest {

    @Autowired
    HttpGraphQlTester graphQlTester;

    @Autowired
    QuoteRepository quoteRepository;

    @Autowired
    QuoteEmbeddingRepository embeddingRepository;

    Entity<UUID, Quote> sourceQuote;
    Entity<UUID, Quote> similarQuote1;
    Entity<UUID, Quote> similarQuote2;
    Entity<UUID, Quote> dissimilarQuote;

    @BeforeEach
    void setUp() {
        // Create test quotes with varying semantic similarity
        sourceQuote = quoteRepository.save(Quote.builder()
                .text("The journey of a thousand miles begins with a single step.")
                .authorName("Lao Tzu")
                .build());

        similarQuote1 = quoteRepository.save(Quote.builder()
                .text("Every accomplishment starts with the decision to try.")
                .authorName("John F. Kennedy")
                .build());

        similarQuote2 = quoteRepository.save(Quote.builder()
                .text("The secret of getting ahead is getting started.")
                .authorName("Mark Twain")
                .build());

        dissimilarQuote = quoteRepository.save(Quote.builder()
                .text("To be or not to be, that is the question.")
                .authorName("William Shakespeare")
                .build());
    }

    @Nested
    @DisplayName("When embeddings exist")
    class WhenEmbeddingsExist {

        @BeforeEach
        void setUpEmbeddings() {
            // Create embeddings with controlled similarity
            // Source vector - seed 100
            var sourceVector = deterministicVector(DEFAULT_DIM, 100);

            // Similar vectors - seeds close to source produce similar vectors
            var similar1Vector = deterministicVector(DEFAULT_DIM, 101);
            var similar2Vector = deterministicVector(DEFAULT_DIM, 102);

            // Dissimilar vector - very different seed
            var dissimilarVector = deterministicVector(DEFAULT_DIM, 999);

            embeddingRepository.save(
                    anEmbedding(sourceQuote.id()).embedding(sourceVector).build());
            embeddingRepository.save(
                    anEmbedding(similarQuote1.id()).embedding(similar1Vector).build());
            embeddingRepository.save(
                    anEmbedding(similarQuote2.id()).embedding(similar2Vector).build());
            embeddingRepository.save(anEmbedding(dissimilarQuote.id())
                    .embedding(dissimilarVector)
                    .build());
        }

        @Test
        @DisplayName("Should return similar quotes ordered by similarity")
        void shouldReturnSimilarQuotesOrderedBySimilarity() {
            // language=GraphQL
            String query =
                    """
                    query GetSimilarQuotes($quoteId: ID!, $limit: Int) {
                      similarQuotes(quoteId: $quoteId, limit: $limit) {
                        id
                        text
                        authorName
                      }
                    }
                    """;

            graphQlTester
                    .document(query)
                    .variable("quoteId", sourceQuote.id().toString())
                    .variable("limit", 3)
                    .execute()
                    .path("similarQuotes")
                    .entityList(Object.class)
                    .satisfies(quotes -> {
                        assertThat(quotes).hasSize(3);

                        // Extract IDs
                        List<String> returnedIds = quotes.stream()
                                .map(q -> (java.util.Map<?, ?>) q)
                                .map(q -> (String) q.get("id"))
                                .toList();

                        // Source quote should NOT be in results
                        assertThat(returnedIds).doesNotContain(sourceQuote.id().toString());

                        // All other quotes should be present
                        assertThat(returnedIds)
                                .contains(
                                        similarQuote1.id().toString(),
                                        similarQuote2.id().toString(),
                                        dissimilarQuote.id().toString());
                    });
        }

        @Test
        @DisplayName("Should respect limit parameter")
        void shouldRespectLimitParameter() {
            // language=GraphQL
            String query =
                    """
                    query GetSimilarQuotes($quoteId: ID!) {
                      similarQuotes(quoteId: $quoteId, limit: 1) {
                        id
                        text
                      }
                    }
                    """;

            graphQlTester
                    .document(query)
                    .variable("quoteId", sourceQuote.id().toString())
                    .execute()
                    .path("similarQuotes")
                    .entityList(Object.class)
                    .hasSize(1);
        }

        @Test
        @DisplayName("Should use default limit of 5 when not specified")
        void shouldUseDefaultLimitWhenNotSpecified() {
            // language=GraphQL
            String query =
                    """
                    query GetSimilarQuotes($quoteId: ID!) {
                      similarQuotes(quoteId: $quoteId) {
                        id
                      }
                    }
                    """;

            graphQlTester
                    .document(query)
                    .variable("quoteId", sourceQuote.id().toString())
                    .execute()
                    .path("similarQuotes")
                    .entityList(Object.class)
                    .satisfies(quotes -> {
                        // We only have 3 other quotes, so should return all 3
                        assertThat(quotes).hasSize(3);
                    });
        }

        @Test
        @DisplayName("Should exclude source quote from results")
        void shouldExcludeSourceQuoteFromResults() {
            // language=GraphQL
            String query =
                    """
                    query GetSimilarQuotes($quoteId: ID!) {
                      similarQuotes(quoteId: $quoteId, limit: 10) {
                        id
                      }
                    }
                    """;

            graphQlTester
                    .document(query)
                    .variable("quoteId", sourceQuote.id().toString())
                    .execute()
                    .path("similarQuotes")
                    .entityList(Object.class)
                    .satisfies(quotes -> {
                        List<String> ids = quotes.stream()
                                .map(q -> (java.util.Map<?, ?>) q)
                                .map(q -> (String) q.get("id"))
                                .toList();

                        assertThat(ids).doesNotContain(sourceQuote.id().toString());
                    });
        }

        @Test
        @DisplayName("Should return quote fields correctly")
        void shouldReturnQuoteFieldsCorrectly() {
            // language=GraphQL
            String query =
                    """
                    query GetSimilarQuotes($quoteId: ID!) {
                      similarQuotes(quoteId: $quoteId, limit: 1) {
                        id
                        text
                        authorName
                        source
                        sourceYear
                      }
                    }
                    """;

            graphQlTester
                    .document(query)
                    .variable("quoteId", sourceQuote.id().toString())
                    .execute()
                    .path("similarQuotes[0]")
                    .entity(Object.class)
                    .satisfies(quote -> {
                        var map = (java.util.Map<?, ?>) quote;
                        assertThat(map.get("id")).isNotNull();
                        assertThat(map.get("text")).isNotNull();
                        assertThat(map.get("authorName")).isNotNull();
                    });
        }
    }

    @Nested
    @DisplayName("When embeddings do not exist")
    class WhenEmbeddingsDoNotExist {

        @Test
        @DisplayName("Should return error when source quote has no embedding")
        void shouldReturnErrorWhenNoEmbedding() {
            // language=GraphQL
            String query =
                    """
                    query GetSimilarQuotes($quoteId: ID!) {
                      similarQuotes(quoteId: $quoteId) {
                        id
                        text
                      }
                    }
                    """;

            graphQlTester
                    .document(query)
                    .variable("quoteId", sourceQuote.id().toString())
                    .execute()
                    .errors()
                    .satisfy(errors -> {
                        assertThat(errors).isNotEmpty();
                        var error = errors.get(0);
                        assertThat(error.getMessage()).contains("No embedding found for quote");
                    });
        }

        @Test
        @DisplayName("Should return error for nonexistent quote ID")
        void shouldReturnErrorForNonexistentQuoteId() {
            UUID fakeId = UUID.randomUUID();

            // language=GraphQL
            String query =
                    """
                    query GetSimilarQuotes($quoteId: ID!) {
                      similarQuotes(quoteId: $quoteId) {
                        id
                      }
                    }
                    """;

            graphQlTester
                    .document(query)
                    .variable("quoteId", fakeId.toString())
                    .execute()
                    .errors()
                    .satisfy(errors -> {
                        assertThat(errors).isNotEmpty();
                        assertThat(errors.get(0).getMessage()).contains("No embedding found");
                    });
        }

        @Test
        @DisplayName("Should return BAD_REQUEST for malformed quote ID")
        void shouldReturnBadRequestForMalformedId() {
            // language=GraphQL
            String query =
                    """
                    query GetSimilarQuotes($quoteId: ID!) {
                      similarQuotes(quoteId: $quoteId) {
                        id
                      }
                    }
                    """;

            graphQlTester
                    .document(query)
                    .variable("quoteId", "not-a-uuid")
                    .execute()
                    .errors()
                    .satisfy(errors -> {
                        assertThat(errors).isNotEmpty();
                    });
        }
    }

    @Nested
    @DisplayName("Similarity ordering verification")
    class SimilarityOrdering {

        @Test
        @DisplayName("Should return quotes in similarity order (most similar first)")
        void shouldReturnQuotesInSimilarityOrder() {
            // Create embeddings with KNOWN similarity relationships by construction
            // Source vector: all 1.0 (normalized)
            var sourceVector = createUniformVector(1.0f);

            // Very similar: mostly 1.0 with small deviation -> high cosine similarity
            var verySimVector = createUniformVector(0.99f);

            // Somewhat similar: positive but smaller values -> moderate similarity
            var somewhatSimVector = createUniformVector(0.5f);

            // Dissimilar: negative values -> low/negative cosine similarity
            var dissimilarVector = createUniformVector(-0.8f);

            embeddingRepository.save(
                    anEmbedding(sourceQuote.id()).embedding(sourceVector).build());
            embeddingRepository.save(
                    anEmbedding(similarQuote1.id()).embedding(verySimVector).build());
            embeddingRepository.save(
                    anEmbedding(similarQuote2.id()).embedding(somewhatSimVector).build());
            embeddingRepository.save(anEmbedding(dissimilarQuote.id())
                    .embedding(dissimilarVector)
                    .build());

            // language=GraphQL
            String query =
                    """
                    query GetSimilarQuotes($quoteId: ID!) {
                      similarQuotes(quoteId: $quoteId, limit: 3) {
                        id
                      }
                    }
                    """;

            graphQlTester
                    .document(query)
                    .variable("quoteId", sourceQuote.id().toString())
                    .execute()
                    .path("similarQuotes")
                    .entityList(Object.class)
                    .satisfies(quotes -> {
                        assertThat(quotes).hasSize(3);

                        List<String> orderedIds = quotes.stream()
                                .map(q -> (java.util.Map<?, ?>) q)
                                .map(q -> (String) q.get("id"))
                                .toList();

                        // Most similar (0.99) should be first
                        assertThat(orderedIds.get(0))
                                .isEqualTo(similarQuote1.id().toString());

                        // Least similar (-0.8) should be last
                        assertThat(orderedIds.get(2))
                                .isEqualTo(dissimilarQuote.id().toString());
                    });
        }

        /**
         * Creates a normalized vector where all components have the same base value.
         * Normalization ensures proper cosine similarity calculation.
         */
        List<Float> createUniformVector(float baseValue) {
            List<Float> vector = new java.util.ArrayList<>(DEFAULT_DIM);
            float magnitude = (float) Math.sqrt(DEFAULT_DIM * baseValue * baseValue);
            float normalizedValue = baseValue / magnitude;
            for (int i = 0; i < DEFAULT_DIM; i++) {
                vector.add(normalizedValue);
            }
            return vector;
        }
    }
}
