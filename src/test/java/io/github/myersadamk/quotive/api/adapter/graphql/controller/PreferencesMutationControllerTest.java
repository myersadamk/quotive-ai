package io.github.myersadamk.quotive.api.adapter.graphql.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.myersadamk.quotive.api.adapter.graphql.model.PreferencesInput;
import io.github.myersadamk.quotive.api.adapter.graphql.model.UserProfileModel;
import io.github.myersadamk.quotive.api.filter.auth.CurrentUserProvider;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.data.repository.UserRepository;
import io.github.myersadamk.quotive.domain.user.UserProfile;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
@DisplayName("PreferencesMutationController")
class PreferencesMutationControllerTest {

    @Mock
    CurrentUserProvider currentUserProvider;

    @Mock
    UserRepository userRepository;

    @Captor
    ArgumentCaptor<UserProfile> profileCaptor;

    @InjectMocks
    PreferencesMutationController controller;

    UUID userId = UUID.randomUUID();
    Instant createdAt = Instant.now();

    @Nested
    @DisplayName("updatePreferences")
    class UpdatePreferences {

        @Test
        @DisplayName("should update langPref for authenticated user")
        void shouldUpdateLangPref() {
            // Given
            var userEntity = new Entity<>(
                    userId,
                    UserProfile.builder()
                            .externalRef("auth0|123")
                            .langPref("en")
                            .build(),
                    new EntityMetadata(createdAt, Instant.now(), true));
            when(currentUserProvider.getCurrentUser()).thenReturn(Optional.of(userEntity));

            var updatedEntity = new Entity<>(
                    userId,
                    UserProfile.builder()
                            .externalRef("auth0|123")
                            .langPref("es")
                            .build(),
                    new EntityMetadata(createdAt, Instant.now(), true));
            when(userRepository.update(eq(userId), any())).thenReturn(Optional.of(updatedEntity));

            // When
            var input = new PreferencesInput("es");
            UserProfileModel result = controller.updatePreferences(input);

            // Then
            assertThat(result.id()).isEqualTo(userId.toString());
            assertThat(result.langPref()).isEqualTo("es");

            verify(userRepository).update(eq(userId), profileCaptor.capture());
            assertThat(profileCaptor.getValue().langPref()).isEqualTo("es");
        }

        @Test
        @DisplayName("should throw AccessDeniedException when not authenticated")
        void shouldThrowWhenNotAuthenticated() {
            // Given
            when(currentUserProvider.getCurrentUser()).thenReturn(Optional.empty());

            // When/Then
            var input = new PreferencesInput("es");
            assertThatThrownBy(() -> controller.updatePreferences(input))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessage("Authentication required");
        }

        @Test
        @DisplayName("should preserve existing langPref when not provided in input")
        void shouldPreserveExistingWhenNotProvided() {
            // Given
            var userEntity = new Entity<>(
                    userId,
                    UserProfile.builder()
                            .externalRef("auth0|123")
                            .langPref("en")
                            .build(),
                    new EntityMetadata(createdAt, Instant.now(), true));
            when(currentUserProvider.getCurrentUser()).thenReturn(Optional.of(userEntity));
            when(userRepository.update(eq(userId), any())).thenReturn(Optional.of(userEntity));

            // When: input with null langPref
            var input = new PreferencesInput(null);
            controller.updatePreferences(input);

            // Then: should preserve "en"
            verify(userRepository).update(eq(userId), profileCaptor.capture());
            assertThat(profileCaptor.getValue().langPref()).isEqualTo("en");
        }
    }
}
