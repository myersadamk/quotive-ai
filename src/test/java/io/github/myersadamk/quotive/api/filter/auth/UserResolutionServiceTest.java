package io.github.myersadamk.quotive.api.filter.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.data.repository.UserRepository;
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

@ExtendWith(MockitoExtension.class)
@DisplayName("UserResolutionService")
class UserResolutionServiceTest {

    @Mock
    UserRepository userRepository;

    UserResolutionService service;

    @Captor
    ArgumentCaptor<UserProfile> profileCaptor;

    @BeforeEach
    void setUp() {
        service = new UserResolutionService(userRepository);
    }

    @Nested
    @DisplayName("resolveUser")
    class ResolveUser {

        @Test
        @DisplayName("should return existing user when found")
        void shouldReturnExistingUser() {
            // Given
            var existingUser = createTestUser("auth0|existing");
            when(userRepository.findByExternalRef("auth0|existing")).thenReturn(Optional.of(existingUser));

            // When
            var result = service.resolveUser("auth0|existing");

            // Then
            assertThat(result).isEqualTo(existingUser);
            verify(userRepository, never()).saveIfAbsent(any());
        }

        @Test
        @DisplayName("should create new user when not found (JIT provisioning)")
        void shouldCreateNewUserWhenNotFound() {
            // Given
            var newUser = createTestUser("auth0|new");
            when(userRepository.findByExternalRef("auth0|new")).thenReturn(Optional.empty());
            when(userRepository.saveIfAbsent(any(UserProfile.class))).thenReturn(newUser);

            // When
            var result = service.resolveUser("auth0|new");

            // Then
            assertThat(result).isEqualTo(newUser);
            verify(userRepository).saveIfAbsent(profileCaptor.capture());
            assertThat(profileCaptor.getValue().externalRef()).isEqualTo("auth0|new");
        }
    }

    private Entity<UUID, UserProfile> createTestUser(String externalRef) {
        var profile =
                UserProfile.builder().externalRef(externalRef).langPref("en").build();
        var metadata = new EntityMetadata(Instant.now(), Instant.now(), true);
        return new Entity<>(UUID.randomUUID(), profile, metadata);
    }
}
