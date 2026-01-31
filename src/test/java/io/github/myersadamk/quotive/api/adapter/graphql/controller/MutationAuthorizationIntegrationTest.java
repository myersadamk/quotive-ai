package io.github.myersadamk.quotive.api.adapter.graphql.controller;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.repository.QuoteRepository;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import io.github.myersadamk.quotive.test.ClockTestConfiguration;
import io.github.myersadamk.quotive.test.testcontainers.PostgresContainer;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.graphql.tester.AutoConfigureHttpGraphQlTester;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.context.ImportTestcontainers;
import org.springframework.context.annotation.Import;
import org.springframework.graphql.test.tester.HttpGraphQlTester;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * Integration tests verifying GraphQL mutation authorization.
 *
 * <p>Uses dev profile with MockAuthFilter to test authentication scenarios. Tests verify that:
 *
 * <ul>
 *   <li>Authenticated users can access mutations (submitFeedback, updatePreferences)
 *   <li>Anonymous users receive UNAUTHORIZED errors for mutations
 *   <li>Queries remain accessible to anonymous users
 * </ul>
 */
@SpringBootTest
@AutoConfigureHttpGraphQlTester
@Import(ClockTestConfiguration.class)
@ImportTestcontainers(PostgresContainer.class)
@ActiveProfiles("dev")
@Transactional
@DisplayName("Mutation Authorization Integration Tests")
class MutationAuthorizationIntegrationTest {

    @Autowired
    HttpGraphQlTester graphQlTester;

    @Autowired
    QuoteRepository quoteRepository;

    Entity<UUID, Quote> testQuote;

    @BeforeEach
    void setUp() {
        testQuote = quoteRepository.save(Quote.builder()
                .text("Test quote for auth")
                .authorName("Test Author")
                .build());
    }

    @Nested
    @DisplayName("submitFeedback mutation")
    class SubmitFeedbackMutation {

        @Test
        @DisplayName("should succeed for authenticated user")
        void shouldSucceedForAuthenticatedUser() {
            // language=GraphQL
            String mutation =
                    """
                    mutation SubmitFeedback($quoteId: ID!, $reaction: Reaction!) {
                      submitFeedback(quoteId: $quoteId, reaction: $reaction) {
                        quoteId
                        reaction
                        createdAt
                      }
                    }
                    """;

            graphQlTester
                    .mutate()
                    .header("X-Test-User", "auth0|test-user-1")
                    .build()
                    .document(mutation)
                    .variable("quoteId", testQuote.id().toString())
                    .variable("reaction", "UPVOTE")
                    .execute()
                    .path("submitFeedback.quoteId")
                    .entity(String.class)
                    .isEqualTo(testQuote.id().toString())
                    .path("submitFeedback.reaction")
                    .entity(String.class)
                    .isEqualTo("UPVOTE")
                    .path("submitFeedback.createdAt")
                    .entity(String.class)
                    .satisfies(createdAt -> assertThat(createdAt).isNotBlank());
        }

        @Test
        @DisplayName("should return UNAUTHORIZED error for anonymous user")
        void shouldReturnUnauthorizedForAnonymous() {
            // language=GraphQL
            String mutation =
                    """
                    mutation SubmitFeedback($quoteId: ID!, $reaction: Reaction!) {
                      submitFeedback(quoteId: $quoteId, reaction: $reaction) {
                        quoteId
                      }
                    }
                    """;

            // No auth headers = anonymous (natural state)
            graphQlTester
                    .document(mutation)
                    .variable("quoteId", testQuote.id().toString())
                    .variable("reaction", "UPVOTE")
                    .execute()
                    .errors()
                    .satisfy(errors -> {
                        assertThat(errors).isNotEmpty();
                        var errorType = errors.get(0).getErrorType().toString();
                        assertThat(errorType).isIn("UNAUTHORIZED", "FORBIDDEN");
                    });
        }
    }

    @Nested
    @DisplayName("updatePreferences mutation")
    class UpdatePreferencesMutation {

        @Test
        @DisplayName("should succeed for authenticated user")
        void shouldSucceedForAuthenticatedUser() {
            // language=GraphQL
            String mutation =
                    """
                    mutation UpdatePreferences($input: PreferencesInput!) {
                      updatePreferences(input: $input) {
                        id
                        langPref
                        createdAt
                      }
                    }
                    """;

            graphQlTester
                    .mutate()
                    .header("X-Test-User", "auth0|test-user-2")
                    .build()
                    .document(mutation)
                    .variable("input", Map.of("langPref", "es"))
                    .execute()
                    .path("updatePreferences.langPref")
                    .entity(String.class)
                    .isEqualTo("es")
                    .path("updatePreferences.id")
                    .entity(String.class)
                    .satisfies(id -> assertThat(id).isNotBlank())
                    .path("updatePreferences.createdAt")
                    .entity(String.class)
                    .satisfies(createdAt -> assertThat(createdAt).isNotBlank());
        }

        @Test
        @DisplayName("should return UNAUTHORIZED error for anonymous user")
        void shouldReturnUnauthorizedForAnonymous() {
            // language=GraphQL
            String mutation =
                    """
                    mutation UpdatePreferences($input: PreferencesInput!) {
                      updatePreferences(input: $input) {
                        id
                      }
                    }
                    """;

            // No auth headers = anonymous (natural state)
            graphQlTester
                    .document(mutation)
                    .variable("input", Map.of("langPref", "es"))
                    .execute()
                    .errors()
                    .satisfy(errors -> {
                        assertThat(errors).isNotEmpty();
                        var errorType = errors.get(0).getErrorType().toString();
                        assertThat(errorType).isIn("UNAUTHORIZED", "FORBIDDEN");
                    });
        }
    }

    @Nested
    @DisplayName("queries remain accessible to anonymous users")
    class QueriesRemainAccessible {

        @Test
        @DisplayName("fetchQuotes should work for anonymous users")
        void fetchQuotesShouldWorkForAnonymous() {
            // language=GraphQL
            String query =
                    """
                    {
                      fetchQuotes(limit: 1) {
                        id
                        text
                        authorName
                      }
                    }
                    """;

            // No auth headers = anonymous (natural state)
            graphQlTester
                    .document(query)
                    .execute()
                    .path("fetchQuotes")
                    .entityList(Object.class)
                    .satisfies(quotes -> assertThat(quotes).isNotEmpty());
        }

        @Test
        @DisplayName("quote query should work for anonymous users")
        void quoteQueryShouldWorkForAnonymous() {
            // language=GraphQL
            String query =
                    """
                    query GetQuote($id: ID!) {
                      quote(id: $id) {
                        id
                        text
                        authorName
                      }
                    }
                    """;

            // No auth headers = anonymous (natural state)
            graphQlTester
                    .document(query)
                    .variable("id", testQuote.id().toString())
                    .execute()
                    .path("quote.id")
                    .entity(String.class)
                    .isEqualTo(testQuote.id().toString())
                    .path("quote.text")
                    .entity(String.class)
                    .isEqualTo("Test quote for auth");
        }

        @Test
        @DisplayName("labels query should work for anonymous users")
        void labelsQueryShouldWorkForAnonymous() {
            // language=GraphQL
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

            // Verify the query executes without errors (accessibility check)
            // Labels may or may not exist depending on seed data
            graphQlTester.document(query).executeAndVerify();
        }
    }
}
