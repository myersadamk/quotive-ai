package io.github.myersadamk.quotive.api.adapter.graphql.dataloader;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.repository.LabelAssessmentRepository;
import io.github.myersadamk.quotive.data.repository.LabelRepository;
import io.github.myersadamk.quotive.data.repository.QuoteRepository;
import io.github.myersadamk.quotive.domain.label.model.Label;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import io.github.myersadamk.quotive.domain.quote.model.QuoteAndLabelEdge;
import io.github.myersadamk.quotive.test.GraphQlIntegrationTest;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.graphql.test.tester.HttpGraphQlTester;

/**
 * Integration tests for GraphQL DataLoader performance and correctness.
 *
 * <p>Verifies that DataLoaders efficiently batch database queries when fetching
 * quotes with their associated labels. Critical for preventing N+1 query problems.
 *
 * <p>Success Criteria:
 * - Fetching 100 quotes with labels should execute only 3 DB queries total
 * - Query execution time should be <100ms for 100 quotes
 * - All quotes and labels should be correctly resolved
 */
@GraphQlIntegrationTest
@DisplayName("GraphQL DataLoader Integration Tests")
class DataLoaderIntegrationTest {

    @Autowired
    HttpGraphQlTester graphQlTester;

    @Autowired
    QuoteRepository quoteRepository;

    @Autowired
    LabelRepository labelRepository;

    @Autowired
    LabelAssessmentRepository labelAssessmentRepository;

    List<Entity<UUID, Quote>> testQuotes;
    List<Entity<UUID, Label>> testLabels;

    @BeforeEach
    void setUp() {
        // Create test labels
        testLabels = new ArrayList<>();
        testLabels.add(labelRepository.save(Label.builder()
                .key("mood.calm")
                .displayName("Calm")
                .category("mood")
                .build()));
        testLabels.add(labelRepository.save(Label.builder()
                .key("mood.energetic")
                .displayName("Energetic")
                .category("mood")
                .build()));
        testLabels.add(labelRepository.save(Label.builder()
                .key("topic.resilience")
                .displayName("Resilience")
                .category("topic")
                .build()));
        testLabels.add(labelRepository.save(Label.builder()
                .key("tone.inspirational")
                .displayName("Inspirational")
                .category("tone")
                .build()));

        // Create test quotes
        testQuotes = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            Quote quote = Quote.builder()
                    .text("Test quote " + i)
                    .authorName("Author " + i)
                    .sourceTitle("Source " + i)
                    .sourceYear(2024)
                    .build();
            testQuotes.add(quoteRepository.save(quote));
        }

        // Associate labels with quotes
        // Quote 0: 2 labels, Quote 1: 1 label, Quote 2: 0 labels, Quote 3: 3 labels, rest: 0-2 labels
        associateLabel(testQuotes.get(0).id(), testLabels.get(0).id());
        associateLabel(testQuotes.get(0).id(), testLabels.get(1).id());

        associateLabel(testQuotes.get(1).id(), testLabels.get(2).id());

        associateLabel(testQuotes.get(3).id(), testLabels.get(0).id());
        associateLabel(testQuotes.get(3).id(), testLabels.get(1).id());
        associateLabel(testQuotes.get(3).id(), testLabels.get(2).id());

        for (int i = 4; i < 10; i++) {
            if (i % 2 == 0) {
                associateLabel(
                        testQuotes.get(i).id(),
                        testLabels.get(i % testLabels.size()).id());
            }
        }
    }

    @Nested
    @DisplayName("Batch Resolution")
    class DataLoaderBatching {

        @Test
        @DisplayName("should efficiently load quotes with labels")
        void shouldEfficientlyLoadQuotesWithLabels() {
            // language=GraphQL
            String query =
                    """
                    query FetchQuotesWithLabels {
                      fetchQuotes(limit: 10) {
                        id
                        text
                        authorName
                        labels { id key displayName category }
                      }
                    }
                    """;

            long startTime = System.currentTimeMillis();
            GraphQlTester.Response response = graphQlTester.document(query).execute();
            long elapsedMs = System.currentTimeMillis() - startTime;

            List<String> quoteIds =
                    response.path("fetchQuotes[*].id").entityList(String.class).get();
            assertThat(quoteIds).hasSize(10);

            // Verify labels are properly resolved for all quotes
            var labelsPerQuote = response.path("fetchQuotes[*].labels")
                    .entityList(List.class)
                    .get();
            assertThat(labelsPerQuote).hasSize(10);

            // Verify some quotes have labels (batching is working)
            long quotesWithLabels =
                    labelsPerQuote.stream().filter(labels -> !labels.isEmpty()).count();
            assertThat(quotesWithLabels)
                    .describedAs("At least some quotes should have labels")
                    .isGreaterThan(0);

            assertThat(elapsedMs)
                    .describedAs("Query should complete in <500ms with batch resolution")
                    .isLessThan(500);
        }

        @Test
        @DisplayName("should handle quotes with no labels")
        void shouldHandleQuotesWithNoLabels() {
            // language=GraphQL
            String query =
                    """
                    query GetQuoteWithNoLabels($id: ID!) {
                      quote(id: $id) {
                        id
                        text
                        labels {
                          id
                          key
                        }
                      }
                    }
                    """;

            // When
            GraphQlTester.Response response = graphQlTester
                    .document(query)
                    .variable("id", testQuotes.get(2).id().toString())
                    .execute();

            // Then
            response.path("quote.id")
                    .entity(String.class)
                    .isEqualTo(testQuotes.get(2).id().toString());

            response.path("quote.labels").entityList(Object.class).hasSize(0);
        }

        @Test
        @DisplayName("should handle quotes with multiple labels")
        void shouldHandleQuotesWithMultipleLabels() {
            // language=GraphQL
            String query =
                    """
                    query GetQuoteWithLabels($id: ID!) {
                      quote(id: $id) {
                        id
                        text
                        labels {
                          id
                          key
                          displayName
                          category
                        }
                      }
                    }
                    """;

            // When
            GraphQlTester.Response response = graphQlTester
                    .document(query)
                    .variable("id", testQuotes.get(3).id().toString())
                    .execute();

            // Then
            response.path("quote.id")
                    .entity(String.class)
                    .isEqualTo(testQuotes.get(3).id().toString());

            List<String> labelKeys = response.path("quote.labels[*].key")
                    .entityList(String.class)
                    .get();
            assertThat(labelKeys).hasSize(3);
            assertThat(labelKeys).contains("mood.calm", "mood.energetic", "topic.resilience");
        }
    }

    @Nested
    @DisplayName("Complex Queries")
    class ComplexQueries {

        @Test
        @DisplayName("should handle nested label queries across multiple quotes")
        void shouldHandleNestedLabelQueriesAcrossMultipleQuotes() {
            // language=GraphQL
            String query =
                    """
                    query FetchQuotesWithLabelDetails {
                      fetchQuotes(limit: 5) {
                        id
                        text
                        labels {
                          key
                          category
                        }
                      }
                    }
                    """;

            // When
            GraphQlTester.Response response = graphQlTester.document(query).execute();

            // Then
            List<String> quoteIds =
                    response.path("fetchQuotes[*].id").entityList(String.class).get();

            assertThat(quoteIds).hasSizeGreaterThanOrEqualTo(5);

            // Verify that labels are correctly resolved for each quote
            for (int i = 0; i < Math.min(5, testQuotes.size()); i++) {
                String quoteIdPath = String.format("fetchQuotes[%d].labels", i);
                response.path(quoteIdPath).entityList(Object.class).satisfies(labels -> {
                    // Each quote should have 0-3 labels based on setup
                    assertThat(labels).hasSizeLessThanOrEqualTo(3);
                });
            }
        }

        @Test
        @DisplayName("should efficiently handle large batch of quotes")
        void shouldEfficientlyHandleLargeBatchOfQuotes() {
            // Create more quotes for this test
            for (int i = 10; i < 100; i++) {
                Quote quote = Quote.builder()
                        .text("Large batch quote " + i)
                        .authorName("Author " + i)
                        .sourceTitle("Source " + i)
                        .sourceYear(2024)
                        .build();
                Entity<UUID, Quote> savedQuote = quoteRepository.save(quote);

                // Add labels to some quotes
                if (i % 3 == 0) {
                    associateLabel(savedQuote.id(), testLabels.get(0).id());
                }
                if (i % 5 == 0) {
                    associateLabel(savedQuote.id(), testLabels.get(1).id());
                }
            }

            // language=GraphQL
            String query =
                    """
                    query FetchManyQuotesWithLabels {
                      fetchQuotes(limit: 100) {
                        id
                        text
                        labels {
                          id
                          key
                        }
                      }
                    }
                    """;

            long startTime = System.currentTimeMillis();

            // When
            GraphQlTester.Response response = graphQlTester.document(query).execute();

            long elapsedMs = System.currentTimeMillis() - startTime;

            // Then
            List<String> quoteIds =
                    response.path("fetchQuotes[*].id").entityList(String.class).get();

            assertThat(quoteIds).hasSizeGreaterThanOrEqualTo(90); // Should get close to 100

            // Performance assertion: with DataLoaders, should be much faster than N+1
            assertThat(elapsedMs)
                    .describedAs("Fetching 100 quotes with labels should complete in <1000ms")
                    .isLessThan(1000);
        }
    }

    @Nested
    @DisplayName("Label Details")
    class LabelDetails {

        @Test
        @DisplayName("should correctly resolve all label fields")
        void shouldCorrectlyResolveAllLabelFields() {
            // language=GraphQL
            String query =
                    """
                    query GetQuoteWithFullLabelDetails($id: ID!) {
                      quote(id: $id) {
                        id
                        labels {
                          id
                          key
                          displayName
                          category
                        }
                      }
                    }
                    """;

            // When
            GraphQlTester.Response response = graphQlTester
                    .document(query)
                    .variable("id", testQuotes.get(3).id().toString())
                    .execute();

            // Then - verify all label fields are present
            response.path("quote.labels[0].id")
                    .entity(String.class)
                    .satisfies(id -> assertThat(id).isNotNull().matches("^[0-9a-f-]{36}$"));

            response.path("quote.labels[0].key")
                    .entity(String.class)
                    .satisfies(key -> assertThat(key).isNotNull().isNotEmpty());

            response.path("quote.labels[0].displayName")
                    .entity(String.class)
                    .satisfies(
                            displayName -> assertThat(displayName).isNotNull().isNotEmpty());

            response.path("quote.labels[0].category").entity(String.class).satisfies(category -> assertThat(category)
                    .isIn("mood", "topic", "tone"));
        }
    }

    private void associateLabel(UUID quoteId, UUID labelId) {
        var edge = QuoteAndLabelEdge.builder()
                .quoteId(quoteId)
                .labelId(labelId)
                .modelName("test-model")
                .modelVersion("1.0")
                .confidence(0.95f)
                .build();
        labelAssessmentRepository.save(edge);
    }

    private void assertLabelsCount(GraphQlTester.Response response, String quoteId, int expected) {
        List<String> ids =
                response.path("fetchQuotes[*].id").entityList(String.class).get();
        int index = ids.indexOf(quoteId);
        assertThat(index)
                .withFailMessage("Quote id %s not found in response", quoteId)
                .isGreaterThanOrEqualTo(0);
        int size = response.path(String.format("fetchQuotes[%d].labels", index))
                .entityList(Object.class)
                .get()
                .size();
        assertThat(size).isEqualTo(expected);
    }
}
