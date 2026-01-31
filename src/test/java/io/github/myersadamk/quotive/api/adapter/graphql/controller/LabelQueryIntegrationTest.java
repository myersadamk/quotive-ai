package io.github.myersadamk.quotive.api.adapter.graphql.controller;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.myersadamk.quotive.domain.label.LabelRegistry;
import io.github.myersadamk.quotive.test.GraphQlIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.graphql.test.tester.HttpGraphQlTester;

/**
 * End-to-end integration tests for Label GraphQL queries.
 *
 * <p>Tests verify the full GraphQL stack with real Postgres database.
 * Uses Testcontainers via @PostgresContainerContextConfiguration for container initialization.
 * All layers (GraphQL, API, domain services, data) are real.
 */
@GraphQlIntegrationTest
@DisplayName("Label GraphQL End-to-End Integration Tests")
class LabelQueryIntegrationTest {

    @Autowired
    private HttpGraphQlTester graphQlTester;

    @Autowired
    private LabelRegistry labelRegistry;

    @BeforeEach
    void setUp() {
        // Use labels that exist in seed data (V5__seed_labels.sql)
        // Avoids cache issues with LabelRegistry.labelIdCache across transactional rollbacks
        labelRegistry.registerLabel("mood.calm");
        labelRegistry.registerLabel("topic.resilience");
    }

    private void assertLabelHasRequiredFields(Object label) {
        assertThat(label).hasFieldOrProperty("id");
        assertThat(label).hasFieldOrProperty("key");
        assertThat(label).hasFieldOrProperty("displayName");
        assertThat(label).hasFieldOrProperty("category");

        var labelMap = (java.util.Map<?, ?>) label;

        assertThat((String) labelMap.get("id")).isNotBlank();
        assertThat((String) labelMap.get("key")).isNotBlank();
        assertThat((String) labelMap.get("displayName")).isNotBlank();
        assertThat((String) labelMap.get("category")).isNotBlank();
    }

    @Test
    @DisplayName("labels query should return all labels")
    void labelsQueryShouldReturnAllLabels() {
        String query =
                """
                {
                  labels {
                    id
                    key
                    displayName
                    category
                  }
                }
                """;
        graphQlTester
                .document(query)
                .execute()
                .path("labels")
                .entityList(Object.class)
                .satisfies(labels -> {
                    assertThat(labels).hasSizeGreaterThanOrEqualTo(2);
                    assertThat(labels).allSatisfy(this::assertLabelHasRequiredFields);
                });
    }

    @Test
    @DisplayName("labels query should return correct data structure")
    void labelsQueryShouldReturnCorrectStructure() {
        String query =
                """
                {
                  labels {
                    key
                    category
                  }
                }
                """;
        graphQlTester
                .document(query)
                .execute()
                .path("labels")
                .entityList(Object.class)
                .satisfies(labels -> {
                    assertThat(labels).hasSizeGreaterThanOrEqualTo(2);
                    var moodCalmOpt = labels.stream()
                            .map(l -> (java.util.Map<?, ?>) l)
                            .filter(l -> "mood.calm".equals(l.get("key")))
                            .findFirst();
                    assertThat(moodCalmOpt).isPresent();
                    assertThat(moodCalmOpt.get().get("category")).isEqualTo("mood");
                    var topicResilienceOpt = labels.stream()
                            .map(l -> (java.util.Map<?, ?>) l)
                            .filter(l -> "topic.resilience".equals(l.get("key")))
                            .findFirst();
                    assertThat(topicResilienceOpt).isPresent();
                    assertThat(topicResilienceOpt.get().get("category")).isEqualTo("topic");
                });
    }

    @Test
    @DisplayName("labelsByCategory query should filter by category")
    void labelsByCategoryShouldFilterByCategory() {
        String query =
                """
                query GetMoodLabels($category: String!) {
                  labelsByCategory(category: $category) {
                    id
                    key
                    displayName
                    category
                  }
                }
                """;
        graphQlTester
                .document(query)
                .variable("category", "mood")
                .execute()
                .path("labelsByCategory")
                .entityList(Object.class)
                .satisfies(labels -> {
                    assertThat(labels).hasSizeGreaterThanOrEqualTo(1);
                    assertThat(labels).allSatisfy(label -> {
                        assertLabelHasRequiredFields(label);
                        var labelMap = (java.util.Map<?, ?>) label;
                        assertThat((String) labelMap.get("category")).isEqualTo("mood");
                    });
                    var moodCalmOpt = labels.stream()
                            .map(l -> (java.util.Map<?, ?>) l)
                            .filter(l -> "mood.calm".equals(l.get("key")))
                            .findFirst();
                    assertThat(moodCalmOpt).isPresent();
                    assertThat(moodCalmOpt.get().get("displayName")).isEqualTo("Calm");
                });
    }

    @Test
    @DisplayName("labelsByCategory query should return empty for nonexistent category")
    void labelsByCategoryShouldReturnEmptyForNonexistentCategory() {
        String query =
                """
                {
                  labelsByCategory(category: "nonexistent") {
                    id
                    key
                  }
                }
                """;
        graphQlTester
                .document(query)
                .execute()
                .path("labelsByCategory")
                .entityList(Object.class)
                .hasSize(0);
    }

    @Test
    @DisplayName("labels query should handle partial field selection")
    void labelsQueryShouldHandlePartialFieldSelection() {
        String query =
                """
                {
                  labels {
                    key
                  }
                }
                """;
        graphQlTester
                .document(query)
                .execute()
                .path("labels")
                .entityList(Object.class)
                .satisfies(labels -> {
                    assertThat(labels).hasSizeGreaterThanOrEqualTo(2);
                    assertThat(labels).allSatisfy(label -> {
                        assertThat(label).hasFieldOrProperty("key");
                        var labelMap = (java.util.Map<?, ?>) label;
                        assertThat((String) labelMap.get("key")).isNotBlank();
                        assertThat(labelMap).hasSize(1);
                    });
                    var keys = labels.stream()
                            .map(l -> (java.util.Map<?, ?>) l)
                            .map(l -> (String) l.get("key"))
                            .toList();
                    assertThat(keys).contains("mood.calm", "topic.resilience");
                });
    }

    @Test
    @DisplayName("should handle GraphQL query with variables")
    void shouldHandleQueryWithVariables() {
        String query =
                """
                query GetCategory($cat: String!) {
                  labelsByCategory(category: $cat) {
                    displayName
                  }
                }
                """;
        graphQlTester
                .document(query)
                .variable("cat", "topic")
                .execute()
                .path("labelsByCategory")
                .entityList(Object.class)
                .satisfies(labels -> {
                    assertThat(labels).hasSizeGreaterThanOrEqualTo(1);
                    var displayNames = labels.stream()
                            .map(l -> (java.util.Map<?, ?>) l)
                            .map(l -> (String) l.get("displayName"))
                            .toList();
                    assertThat(displayNames).contains("Resilience");
                });
    }

    @Test
    @DisplayName("labels query should expose confidence and rationale fields (nullable) without error")
    void labelsQueryShouldExposeConfidenceAndRationaleNullable() {
        String query =
                """
                {
                  labels {
                    id
                    key
                    confidence
                    rationale
                  }
                }
                """;
        graphQlTester
                .document(query)
                .execute()
                .path("labels")
                .entityList(Object.class)
                .satisfies(labels -> {
                    assertThat(labels).hasSizeGreaterThanOrEqualTo(2);
                    labels.forEach(label -> {
                        var map = (java.util.Map<?, ?>) label;
                        // Explicitly assert required keys to avoid generics issues
                        assertThat(map.containsKey("id")).isTrue();
                        assertThat(map.containsKey("key")).isTrue();
                        assertThat(map.containsKey("confidence")).isTrue();
                        assertThat(map.containsKey("rationale")).isTrue();
                        // Domain registration didn't set confidence/rationale; they should be null
                        assertThat(map.get("confidence")).isNull();
                        assertThat(map.get("rationale")).isNull();
                    });
                });
    }
}
