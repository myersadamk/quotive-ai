package io.github.myersadamk.quotive.api.adapter.graphql.controller;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.repository.LabelAssessmentRepository;
import io.github.myersadamk.quotive.data.repository.LabelRepository;
import io.github.myersadamk.quotive.data.repository.QuoteRepository;
import io.github.myersadamk.quotive.domain.label.LabelRegistry;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import io.github.myersadamk.quotive.domain.quote.model.QuoteAndLabelEdge;
import io.github.myersadamk.quotive.test.GraphQlIntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.graphql.test.tester.HttpGraphQlTester;

/**
 * End-to-end integration tests for Quote GraphQL queries.
 *
 * <p>Tests verify the full GraphQL stack with real Postgres database.
 * Uses Testcontainers via @PostgresContainerContextConfiguration for container initialization.
 * All layers (GraphQL, API, domain services, data) are real.
 *
 * <p>Pattern: Use GraphQlTester for fluent GraphQL query testing.
 * Data is persisted to the test database for realistic scenarios.
 */
@GraphQlIntegrationTest
@DisplayName("Quote GraphQL End-to-End Integration Tests")
class QuoteQueryIntegrationTest {

    @Autowired
    private HttpGraphQlTester graphQlTester;

    @Autowired
    private QuoteRepository quoteRepository;

    @Autowired
    private LabelRepository labelRepository;

    @Autowired
    private LabelAssessmentRepository labelAssessmentRepository;

    @Autowired
    private LabelRegistry labelRegistry;

    private Entity<UUID, Quote> testQuote;

    @BeforeEach
    void setUp() {
        // Insert test data
        Quote quote = Quote.builder()
                .text("The only way to do great work is to love what you do.")
                .authorName("Steve Jobs")
                .sourceTitle("Stanford Commencement")
                .sourceYear(2005)
                .build();
        testQuote = quoteRepository.save(quote);
    }

    @Test
    @DisplayName("quote query should return quote by ID")
    void quoteQueryShouldReturnQuoteById() {
        // language=GraphQL
        String query =
                """
                query GetQuote($id: ID!) {
                  quote(id: $id) {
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
                .variable("id", testQuote.id().toString())
                .execute()
                .path("quote.id")
                .entity(String.class)
                .isEqualTo(testQuote.id().toString())
                .path("quote.text")
                .entity(String.class)
                .isEqualTo("The only way to do great work is to love what you do.")
                .path("quote.authorName")
                .entity(String.class)
                .isEqualTo("Steve Jobs")
                .path("quote.source")
                .entity(String.class)
                .isEqualTo("Stanford Commencement")
                .path("quote.sourceYear")
                .entity(Integer.class)
                .isEqualTo(2005);
    }

    @Test
    @DisplayName("quote query should return null for nonexistent ID")
    void quoteQueryShouldReturnNullForNonexistentId() {
        // language=GraphQL
        String query =
                """
                {
                  quote(id: "00000000-0000-0000-0000-000000000000") {
                    id
                    text
                  }
                }
                """;

        graphQlTester.document(query).execute().path("quote").valueIsNull();
    }

    @Test
    @DisplayName("quote query should handle partial field selection")
    void quoteQueryShouldHandlePartialFieldSelection() {
        // language=GraphQL
        String query =
                """
                query GetQuote($id: ID!) {
                  quote(id: $id) {
                    text
                    authorName
                  }
                }
                """;

        graphQlTester
                .document(query)
                .variable("id", testQuote.id().toString())
                .execute()
                .path("quote")
                .entity(Object.class)
                .satisfies(quote -> {
                    assertThat(quote).hasFieldOrProperty("text");
                    assertThat(quote).hasFieldOrProperty("authorName");
                });
    }

    @Test
    @DisplayName("fetchQuotes query should return quotes")
    void fetchQuotesQueryShouldReturnQuotes() {
        // language=GraphQL
        String query =
                """
                {
                  fetchQuotes {
                    id
                    text
                    authorName
                  }
                }
                """;

        graphQlTester
                .document(query)
                .execute()
                .path("fetchQuotes")
                .entityList(Object.class)
                .satisfies(quotes -> {
                    assertThat(quotes).isNotEmpty();
                    Object firstQuote = quotes.get(0);
                    assertThat(firstQuote).hasFieldOrProperty("id");
                    assertThat(firstQuote).hasFieldOrProperty("text");
                    assertThat(firstQuote).hasFieldOrProperty("authorName");
                });
    }

    @Test
    @DisplayName("fetchQuotes query should handle nullable fields")
    void fetchQuotesQueryShouldHandleNullableFields() {
        // Insert quote with nullable fields
        Quote minimalQuote =
                Quote.builder().text("Minimal quote").authorName("Unknown").build();
        quoteRepository.save(minimalQuote);

        // language=GraphQL
        String query =
                """
                {
                  fetchQuotes {
                    id
                    text
                    authorName
                    source
                    sourceYear
                  }
                }
                """;

        // Just verify it executes without error and returns quotes
        graphQlTester
                .document(query)
                .execute()
                .path("fetchQuotes")
                .entityList(Object.class)
                .satisfies(quotes -> {
                    assertThat(quotes).isNotEmpty();
                });
    }

    @Test
    @DisplayName("fetchQuotes query should accept limit parameter")
    void fetchQuotesQueryShouldAcceptLimitParameter() {
        // language=GraphQL
        String query =
                """
                query GetQuotes($limit: Int) {
                  fetchQuotes(limit: $limit) {
                    id
                    text
                  }
                }
                """;

        graphQlTester
                .document(query)
                .variable("limit", 1)
                .execute()
                .path("fetchQuotes")
                .entityList(Object.class)
                .satisfies(quotes -> assertThat(quotes).hasSize(1));
    }

    @Test
    @DisplayName("should support multiple queries in single request")
    void shouldSupportMultipleQueriesInSingleRequest() {
        // language=GraphQL
        String query =
                """
                query GetQuoteAndFetch($id: ID!) {
                  quote(id: $id) {
                    text
                  }
                  fetchQuotes(limit: 1) {
                    text
                  }
                }
                """;

        graphQlTester
                .document(query)
                .variable("id", testQuote.id().toString())
                .execute()
                .path("quote.text")
                .entity(String.class)
                .isEqualTo("The only way to do great work is to love what you do.")
                .path("fetchQuotes")
                .entityList(Object.class)
                .satisfies(quotes -> assertThat(quotes).isNotEmpty());
    }

    @Test
    @DisplayName("should handle query aliases")
    void shouldHandleQueryAliases() {
        // language=GraphQL
        String query =
                """
                query GetQuotes($id: ID!) {
                  firstQuote: quote(id: $id) {
                    text
                  }
                  secondQuotes: fetchQuotes(limit: 1) {
                    text
                  }
                }
                """;

        graphQlTester
                .document(query)
                .variable("id", testQuote.id().toString())
                .execute()
                .path("firstQuote.text")
                .entity(String.class)
                .isEqualTo("The only way to do great work is to love what you do.")
                .path("secondQuotes")
                .entityList(Object.class)
                .satisfies(quotes -> assertThat(quotes).isNotEmpty());
    }

    @Test
    @DisplayName("quote query should return BAD_REQUEST error for malformed ID")
    void quoteQueryShouldReturnErrorForMalformedId() {
        // language=GraphQL
        String query =
                """
                query GetQuote($id: ID!) {
                  quote(id: $id) {
                    id
                  }
                }
                """;

        graphQlTester
                .document(query)
                .variable("id", "not-a-uuid")
                .execute()
                .errors()
                .satisfy(errors -> {
                    assertThat(errors).isNotEmpty();
                    var first = errors.get(0);
                    assertThat(first.getMessage()).contains("Invalid ID format");
                    // Spring GraphQL sets errorType via ErrorClassification
                    assertThat(first.getErrorType().toString()).isEqualTo("BAD_REQUEST");
                })
                .path("quote")
                .valueIsNull();
    }

    @Test
    @DisplayName("multi query should return error for malformed quote ID but still resolve other query")
    void multiQueryShouldReturnErrorForMalformedQuoteAndResolveOtherQuery() {
        // language=GraphQL
        String query =
                """
                query GetQuoteAndFetch($badId: ID!, $limit: Int) {
                  bad: quote(id: $badId) { id }
                  good: fetchQuotes(limit: $limit) { id text }
                }
                """;

        graphQlTester
                .document(query)
                .variable("badId", "not-a-uuid")
                .variable("limit", 1)
                .execute()
                .errors()
                .satisfy(errors -> assertThat(errors).isNotEmpty())
                .path("bad")
                .valueIsNull()
                .path("good")
                .entityList(Object.class)
                .satisfies(list -> assertThat(list).hasSize(1));
    }

    @Test
    @DisplayName("quote query should return labels with confidence and rationale")
    void quoteQueryShouldReturnLabelsWithConfidenceAndRationale() {
        // Given: A quote with labels that have confidence and rationale
        Quote quote = Quote.builder()
                .text("To be or not to be, that is the question.")
                .authorName("William Shakespeare")
                .sourceTitle("Hamlet")
                .build();
        Entity<UUID, Quote> savedQuote = quoteRepository.save(quote);

        // Register labels in the catalog
        labelRegistry.registerLabel("mood.contemplative");
        labelRegistry.registerLabel("topic.philosophy");

        // Get label IDs
        UUID contemplativeLabelId = labelRepository
                .findByKeyAndCategory("mood.contemplative", "mood")
                .map(Entity::id)
                .orElseThrow();
        UUID philosophyLabelId = labelRepository
                .findByKeyAndCategory("topic.philosophy", "topic")
                .map(Entity::id)
                .orElseThrow();

        // Create edges with confidence and rationale
        var edge1 = QuoteAndLabelEdge.builder()
                .quoteId(savedQuote.id())
                .labelId(contemplativeLabelId)
                .modelName("test-model")
                .modelVersion("1.0")
                .confidence(0.92f)
                .rationale("The quote deeply reflects on existential questions")
                .build();

        var edge2 = QuoteAndLabelEdge.builder()
                .quoteId(savedQuote.id())
                .labelId(philosophyLabelId)
                .modelName("test-model")
                .modelVersion("1.0")
                .confidence(0.88f)
                .rationale("Explores fundamental philosophical themes about existence")
                .build();

        labelAssessmentRepository.save(edge1);
        labelAssessmentRepository.save(edge2);

        // When: Query the quote with labels including confidence and rationale
        // language=GraphQL
        String query =
                """
                query GetQuoteWithLabels($id: ID!) {
                  quote(id: $id) {
                    id
                    text
                    authorName
                    labels {
                      key
                      displayName
                      category
                      confidence
                      rationale
                    }
                  }
                }
                """;

        // Then: All label fields including confidence and rationale should be returned
        graphQlTester
                .document(query)
                .variable("id", savedQuote.id().toString())
                .execute()
                .path("quote.id")
                .entity(String.class)
                .isEqualTo(savedQuote.id().toString())
                .path("quote.labels")
                .entityList(Object.class)
                .satisfies(labels -> {
                    assertThat(labels).hasSize(2);

                    // Find the contemplative label
                    var contemplativeLabel = labels.stream()
                            .map(l -> (java.util.Map<?, ?>) l)
                            .filter(l -> "mood.contemplative".equals(l.get("key")))
                            .findFirst()
                            .orElseThrow();

                    assertThat(contemplativeLabel.get("key")).isEqualTo("mood.contemplative");
                    assertThat(contemplativeLabel.get("displayName")).isEqualTo("Contemplative");
                    assertThat(contemplativeLabel.get("category")).isEqualTo("mood");
                    assertThat(contemplativeLabel.get("confidence")).isEqualTo(0.92);
                    assertThat(contemplativeLabel.get("rationale"))
                            .isEqualTo("The quote deeply reflects on existential questions");

                    // Find the philosophy label
                    var philosophyLabel = labels.stream()
                            .map(l -> (java.util.Map<?, ?>) l)
                            .filter(l -> "topic.philosophy".equals(l.get("key")))
                            .findFirst()
                            .orElseThrow();

                    assertThat(philosophyLabel.get("key")).isEqualTo("topic.philosophy");
                    assertThat(philosophyLabel.get("displayName")).isEqualTo("Philosophy");
                    assertThat(philosophyLabel.get("category")).isEqualTo("topic");
                    assertThat(philosophyLabel.get("confidence")).isEqualTo(0.88);
                    assertThat(philosophyLabel.get("rationale"))
                            .isEqualTo("Explores fundamental philosophical themes about existence");
                });
    }

    @Test
    @DisplayName("fetchQuotes query should return labels with confidence and rationale")
    void fetchQuotesQueryShouldReturnLabelsWithConfidenceAndRationale() {
        // Given: A quote with a label
        Quote quote = Quote.builder()
                .text("The unexamined life is not worth living.")
                .authorName("Socrates")
                .build();
        Entity<UUID, Quote> savedQuote = quoteRepository.save(quote);

        // Register label
        labelRegistry.registerLabel("topic.wisdom");
        UUID wisdomLabelId = labelRepository
                .findByKeyAndCategory("topic.wisdom", "topic")
                .map(Entity::id)
                .orElseThrow();

        // Create edge with confidence and rationale
        var edge = QuoteAndLabelEdge.builder()
                .quoteId(savedQuote.id())
                .labelId(wisdomLabelId)
                .modelName("test-model")
                .modelVersion("1.0")
                .confidence(0.95f)
                .rationale("Classic wisdom about self-reflection and meaningful living")
                .build();

        labelAssessmentRepository.save(edge);

        // When: Query fetchQuotes with labels
        // language=GraphQL
        String query =
                """
                {
                  fetchQuotes(limit: 100) {
                    id
                    text
                    labels {
                      key
                      displayName
                      confidence
                      rationale
                    }
                  }
                }
                """;

        // Then: Labels should include confidence and rationale
        graphQlTester
                .document(query)
                .execute()
                .path("fetchQuotes")
                .entityList(Object.class)
                .satisfies(quotes -> {

                    // Find our test quote
                    var testQuoteResult = quotes.stream()
                            .map(q -> (java.util.Map<?, ?>) q)
                            .filter(q -> savedQuote.id().toString().equals(q.get("id")))
                            .findFirst();

                    assertThat(testQuoteResult).isPresent();

                    var labels = (java.util.List<?>) testQuoteResult.get().get("labels");
                    assertThat(labels).isNotEmpty();

                    var wisdomLabel = (java.util.Map<?, ?>) labels.get(0);
                    assertThat(wisdomLabel.get("key")).isEqualTo("topic.wisdom");
                    assertThat(wisdomLabel.get("confidence")).isEqualTo(0.95);
                    assertThat(wisdomLabel.get("rationale"))
                            .isEqualTo("Classic wisdom about self-reflection and meaningful living");
                });
    }
}
