package io.github.myersadamk.quotive.api.adapter.graphql.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.myersadamk.quotive.api.adapter.graphql.model.FeedbackModel;
import io.github.myersadamk.quotive.api.filter.auth.CurrentUserProvider;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.data.repository.UserFeedbackRepository;
import io.github.myersadamk.quotive.domain.user.UserFeedback;
import io.github.myersadamk.quotive.domain.user.UserProfile;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
@DisplayName("FeedbackMutationController")
class FeedbackMutationControllerTest {

    @Mock
    CurrentUserProvider currentUserProvider;

    @Mock
    UserFeedbackRepository userFeedbackRepository;

    @Captor
    ArgumentCaptor<UserFeedback> feedbackCaptor;

    FeedbackMutationController controller;

    UUID userId = UUID.randomUUID();
    UUID quoteId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        controller = new FeedbackMutationController(currentUserProvider, userFeedbackRepository);
    }

    @Nested
    @DisplayName("submitFeedback")
    class SubmitFeedback {

        @Test
        @DisplayName("should save feedback for authenticated user")
        void shouldSaveFeedbackForAuthenticatedUser() {
            // Given
            var userEntity = new Entity<>(
                    userId,
                    UserProfile.builder().externalRef("auth0|123").build(),
                    new EntityMetadata(Instant.now(), Instant.now(), true));
            when(currentUserProvider.getCurrentUser()).thenReturn(Optional.of(userEntity));

            var savedFeedback = UserFeedback.builder()
                    .userId(userId)
                    .quoteId(quoteId)
                    .event("like")
                    .strength(1.0f)
                    .createdAt(Instant.now())
                    .build();
            when(userFeedbackRepository.save(any())).thenReturn(savedFeedback);

            // When
            FeedbackModel result = controller.submitFeedback(quoteId.toString(), "UPVOTE");

            // Then
            assertThat(result.quoteId()).isEqualTo(quoteId.toString());
            assertThat(result.reaction()).isEqualTo("UPVOTE");

            verify(userFeedbackRepository).save(feedbackCaptor.capture());
            var captured = feedbackCaptor.getValue();
            assertThat(captured.userId()).isEqualTo(userId);
            assertThat(captured.quoteId()).isEqualTo(quoteId);
            assertThat(captured.event()).isEqualTo("like");
        }

        @Test
        @DisplayName("should throw AccessDeniedException when not authenticated")
        void shouldThrowWhenNotAuthenticated() {
            // Given
            when(currentUserProvider.getCurrentUser()).thenReturn(Optional.empty());

            // When/Then
            assertThatThrownBy(() -> controller.submitFeedback(quoteId.toString(), "UPVOTE"))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessage("Authentication required");
        }

        @Test
        @DisplayName("should map DOWNVOTE to dislike event")
        void shouldMapDownvoteToDislike() {
            // Given
            var userEntity = new Entity<>(
                    userId,
                    UserProfile.builder().externalRef("auth0|123").build(),
                    new EntityMetadata(Instant.now(), Instant.now(), true));
            when(currentUserProvider.getCurrentUser()).thenReturn(Optional.of(userEntity));

            var savedFeedback = UserFeedback.builder()
                    .userId(userId)
                    .quoteId(quoteId)
                    .event("dislike")
                    .strength(1.0f)
                    .createdAt(Instant.now())
                    .build();
            when(userFeedbackRepository.save(any())).thenReturn(savedFeedback);

            // When
            controller.submitFeedback(quoteId.toString(), "DOWNVOTE");

            // Then
            verify(userFeedbackRepository).save(feedbackCaptor.capture());
            assertThat(feedbackCaptor.getValue().event()).isEqualTo("dislike");
        }

        @Test
        @DisplayName("should map FAVORITE to save event")
        void shouldMapFavoriteToSave() {
            // Given
            var userEntity = new Entity<>(
                    userId,
                    UserProfile.builder().externalRef("auth0|123").build(),
                    new EntityMetadata(Instant.now(), Instant.now(), true));
            when(currentUserProvider.getCurrentUser()).thenReturn(Optional.of(userEntity));

            var savedFeedback = UserFeedback.builder()
                    .userId(userId)
                    .quoteId(quoteId)
                    .event("save")
                    .strength(1.0f)
                    .createdAt(Instant.now())
                    .build();
            when(userFeedbackRepository.save(any())).thenReturn(savedFeedback);

            // When
            controller.submitFeedback(quoteId.toString(), "FAVORITE");

            // Then
            verify(userFeedbackRepository).save(feedbackCaptor.capture());
            assertThat(feedbackCaptor.getValue().event()).isEqualTo("save");
        }

        @Test
        @DisplayName("should throw IllegalArgumentException for unknown reaction")
        void shouldThrowForUnknownReaction() {
            // Given
            var userEntity = new Entity<>(
                    userId,
                    UserProfile.builder().externalRef("auth0|123").build(),
                    new EntityMetadata(Instant.now(), Instant.now(), true));
            when(currentUserProvider.getCurrentUser()).thenReturn(Optional.of(userEntity));

            // When/Then
            assertThatThrownBy(() -> controller.submitFeedback(quoteId.toString(), "INVALID_REACTION"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Unknown reaction: INVALID_REACTION");
        }

        @Test
        @DisplayName("should throw IllegalArgumentException for invalid UUID")
        void shouldThrowForInvalidUUID() {
            // Given
            var userEntity = new Entity<>(
                    userId,
                    UserProfile.builder().externalRef("auth0|123").build(),
                    new EntityMetadata(Instant.now(), Instant.now(), true));
            when(currentUserProvider.getCurrentUser()).thenReturn(Optional.of(userEntity));

            // When/Then
            assertThatThrownBy(() -> controller.submitFeedback("not-a-valid-uuid", "UPVOTE"))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
