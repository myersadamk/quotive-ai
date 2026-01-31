package io.github.myersadamk.quotive.api.adapter.graphql.controller;

import static io.github.myersadamk.quotive.data.entity.LabelTestBuilder.aMoodLabel;
import static io.github.myersadamk.quotive.data.entity.LabelTestBuilder.aTopicLabel;
import static io.github.myersadamk.quotive.data.entity.QuoteEmbeddingTestBuilder.DEFAULT_DIM;
import static io.github.myersadamk.quotive.data.entity.QuoteEmbeddingTestBuilder.anEmbedding;
import static io.github.myersadamk.quotive.data.entity.QuoteEmbeddingTestBuilder.deterministicVector;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.repository.LabelAssessmentRepository;
import io.github.myersadamk.quotive.data.repository.LabelRepository;
import io.github.myersadamk.quotive.data.repository.QuoteEmbeddingRepository;
import io.github.myersadamk.quotive.data.repository.QuoteRepository;
import io.github.myersadamk.quotive.domain.label.model.Label;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import io.github.myersadamk.quotive.domain.quote.model.QuoteAndLabelEdge;
import io.github.myersadamk.quotive.test.GraphQlIntegrationTest;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.graphql.test.tester.HttpGraphQlTester;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * End-to-end integration tests for searchQuotes GraphQL query.
 *
 * <p>Tests verify the full GraphQL stack including:
 * - Text query to embedding conversion (mocked)
 * - Vector similarity search via pgvector
 * - Tag filtering
 * - Error handling for embeddings not ready
 *
 * <p>Uses Testcontainers for real PostgreSQL with pgvector extension.
 */
@GraphQlIntegrationTest
@DisplayName("searchQuotes GraphQL End-to-End Integration Tests")
class SearchQuotesIntegrationTest {

    @Autowired
    HttpGraphQlTester graphQlTester;

    @Autowired
    QuoteRepository quoteRepository;

    @Autowired
    QuoteEmbeddingRepository embeddingRepository;

    @Autowired
    LabelRepository labelRepository;

    @Autowired
    LabelAssessmentRepository labelAssessmentRepository;

    @MockitoBean
    EmbeddingModel embeddingModel;

    Entity<UUID, Quote> loveQuote;
    Entity<UUID, Quote> courageQuote;
    Entity<UUID, Quote> wisdomQuote;

    @BeforeEach
    void setUp() {
        // Create test quotes
        loveQuote = quoteRepository.save(Quote.builder()
                .text("Love is patient, love is kind.")
                .authorName("Paul the Apostle")
                .build());

        courageQuote = quoteRepository.save(Quote.builder()
                .text("Courage is not the absence of fear, but action in spite of it.")
                .authorName("Mark Twain")
                .build());

        wisdomQuote = quoteRepository.save(Quote.builder()
                .text("The only true wisdom is in knowing you know nothing.")
                .authorName("Socrates")
                .build());
    }

    @Nested
    @DisplayName("When embeddings exist")
    class WhenEmbeddingsExist {

        @BeforeEach
        void setUpEmbeddings() {
            // Create embeddings with controlled similarity
            var loveVector = deterministicVector(DEFAULT_DIM, 100);
            var courageVector = deterministicVector(DEFAULT_DIM, 101); // similar to love
            var wisdomVector = deterministicVector(DEFAULT_DIM, 999); // dissimilar

            embeddingRepository.save(
                    anEmbedding(loveQuote.id()).embedding(loveVector).build());
            embeddingRepository.save(
                    anEmbedding(courageQuote.id()).embedding(courageVector).build());
            embeddingRepository.save(
                    anEmbedding(wisdomQuote.id()).embedding(wisdomVector).build());

            // Mock the embedding model to return a vector similar to loveVector
            var queryVector = deterministicVector(DEFAULT_DIM, 100);
            float[] queryArray = toFloatArray(queryVector);
            when(embeddingModel.call(any())).thenReturn(new EmbeddingResponse(List.of(new Embedding(queryArray, 0))));
        }

        @Test
        @DisplayName("Should return quotes similar to text query")
        void shouldReturnSimilarQuotesForTextQuery() {
            // language=GraphQL
            String query =
                    """
                    query SearchQuotes($query: String!, $limit: Int) {
                      searchQuotes(query: $query, limit: $limit) {
                        id
                        text
                        authorName
                      }
                    }
                    """;

            graphQlTester
                    .document(query)
                    .variable("query", "love and compassion")
                    .variable("limit", 3)
                    .execute()
                    .path("searchQuotes")
                    .entityList(Object.class)
                    .satisfies(quotes -> {
                        assertThat(quotes).hasSize(3);

                        // First result should be most similar (love quote)
                        var firstQuote = (Map<?, ?>) quotes.get(0);
                        assertThat(firstQuote.get("id"))
                                .isEqualTo(loveQuote.id().toString());
                    });
        }

        @Test
        @DisplayName("Should respect limit parameter")
        void shouldRespectLimitParameter() {
            // language=GraphQL
            String query =
                    """
                    query SearchQuotes($query: String!) {
                      searchQuotes(query: $query, limit: 1) {
                        id
                      }
                    }
                    """;

            graphQlTester
                    .document(query)
                    .variable("query", "love")
                    .execute()
                    .path("searchQuotes")
                    .entityList(Object.class)
                    .hasSize(1);
        }

        @Test
        @DisplayName("Should use default limit of 10 when not specified")
        void shouldUseDefaultLimitWhenNotSpecified() {
            // language=GraphQL
            String query =
                    """
                    query SearchQuotes($query: String!) {
                      searchQuotes(query: $query) {
                        id
                      }
                    }
                    """;

            graphQlTester
                    .document(query)
                    .variable("query", "wisdom")
                    .execute()
                    .path("searchQuotes")
                    .entityList(Object.class)
                    .satisfies(quotes -> {
                        // We only have 3 quotes, so should return all 3
                        assertThat(quotes).hasSize(3);
                    });
        }

        @Test
        @DisplayName("Should return empty list for blank query")
        void shouldReturnEmptyListForBlankQuery() {
            // language=GraphQL
            String query =
                    """
                    query SearchQuotes($query: String!) {
                      searchQuotes(query: $query) {
                        id
                      }
                    }
                    """;

            graphQlTester
                    .document(query)
                    .variable("query", "   ")
                    .execute()
                    .path("searchQuotes")
                    .entityList(Object.class)
                    .hasSize(0);
        }

        @Nested
        @DisplayName("With tag filtering")
        class WithTagFiltering {

            Entity<UUID, Label> moodCalmLabel;
            Entity<UUID, Label> topicCourageLabel;

            @BeforeEach
            void setUpLabels() {
                // Create labels
                moodCalmLabel = labelRepository.save(aMoodLabel("calm").build());
                topicCourageLabel = labelRepository.save(aTopicLabel("courage").build());

                // Associate labels with quotes
                labelAssessmentRepository.save(QuoteAndLabelEdge.builder()
                        .quoteId(loveQuote.id())
                        .labelId(moodCalmLabel.id())
                        .modelName("test-model")
                        .modelVersion("v1")
                        .confidence(0.9f)
                        .build());

                labelAssessmentRepository.save(QuoteAndLabelEdge.builder()
                        .quoteId(courageQuote.id())
                        .labelId(topicCourageLabel.id())
                        .modelName("test-model")
                        .modelVersion("v1")
                        .confidence(0.85f)
                        .build());

                // wisdomQuote has no labels
            }

            @Test
            @DisplayName("Should filter results by tags")
            void shouldFilterByTags() {
                // language=GraphQL
                String query =
                        """
                        query SearchQuotes($query: String!, $tags: [String!]) {
                          searchQuotes(query: $query, tags: $tags, limit: 10) {
                            id
                            text
                          }
                        }
                        """;

                graphQlTester
                        .document(query)
                        .variable("query", "life lessons")
                        .variable("tags", List.of("mood.calm"))
                        .execute()
                        .path("searchQuotes")
                        .entityList(Object.class)
                        .satisfies(quotes -> {
                            assertThat(quotes).hasSize(1);

                            var quote = (Map<?, ?>) quotes.get(0);
                            assertThat(quote.get("id")).isEqualTo(loveQuote.id().toString());
                        });
            }

            @Test
            @DisplayName("Should return quotes matching any of the provided tags")
            void shouldMatchAnyTag() {
                // language=GraphQL
                String query =
                        """
                        query SearchQuotes($query: String!, $tags: [String!]) {
                          searchQuotes(query: $query, tags: $tags, limit: 10) {
                            id
                          }
                        }
                        """;

                graphQlTester
                        .document(query)
                        .variable("query", "philosophy")
                        .variable("tags", List.of("mood.calm", "topic.courage"))
                        .execute()
                        .path("searchQuotes")
                        .entityList(Object.class)
                        .satisfies(quotes -> {
                            // Should return both love and courage quotes
                            assertThat(quotes).hasSize(2);

                            List<String> ids = quotes.stream()
                                    .map(q -> (Map<?, ?>) q)
                                    .map(q -> (String) q.get("id"))
                                    .toList();

                            assertThat(ids)
                                    .containsExactlyInAnyOrder(
                                            loveQuote.id().toString(),
                                            courageQuote.id().toString());
                        });
            }

            @Test
            @DisplayName("Should return empty when no quotes match tags")
            void shouldReturnEmptyWhenNoTagsMatch() {
                // language=GraphQL
                String query =
                        """
                        query SearchQuotes($query: String!, $tags: [String!]) {
                          searchQuotes(query: $query, tags: $tags) {
                            id
                          }
                        }
                        """;

                graphQlTester
                        .document(query)
                        .variable("query", "anything")
                        .variable("tags", List.of("nonexistent.tag"))
                        .execute()
                        .path("searchQuotes")
                        .entityList(Object.class)
                        .hasSize(0);
            }
        }

        float[] toFloatArray(List<Float> list) {
            float[] array = new float[list.size()];
            for (int i = 0; i < list.size(); i++) {
                array[i] = list.get(i);
            }
            return array;
        }
    }

    @Nested
    @DisplayName("When embeddings do not exist")
    class WhenEmbeddingsDoNotExist {

        @Test
        @DisplayName("Should return retryable error")
        void shouldReturnRetryableError() {
            // language=GraphQL
            String query =
                    """
                    query SearchQuotes($query: String!) {
                      searchQuotes(query: $query) {
                        id
                      }
                    }
                    """;

            graphQlTester
                    .document(query)
                    .variable("query", "love")
                    .execute()
                    .errors()
                    .satisfy(errors -> {
                        assertThat(errors).isNotEmpty();

                        var error = errors.get(0);
                        assertThat(error.getMessage()).contains("temporarily unavailable");
                        assertThat(error.getMessage()).contains("try again later");

                        // Verify retryable extension
                        assertThat(error.getExtensions()).containsEntry("retryable", true);
                    });
        }
    }
}
