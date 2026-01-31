package io.github.myersadamk.quotive.data.repository;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.myersadamk.quotive.domain.user.UserProfile;
import io.github.myersadamk.quotive.test.DataJooqTest;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

@DataJooqTest
@Import(UserRepository.class)
@DisplayName("UserRepository")
class UserRepositoryTest {

    @Autowired
    UserRepository userRepository;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
    }

    @Nested
    @DisplayName("findByExternalRef")
    class FindByExternalRef {

        @Test
        @DisplayName("should return user when external ref exists")
        void shouldReturnUserWhenExists() {
            // Given
            var profile = UserProfile.builder()
                    .externalRef("auth0|abc123")
                    .langPref("en")
                    .build();
            userRepository.save(profile);

            // When
            var result = userRepository.findByExternalRef("auth0|abc123");

            // Then
            assertThat(result).isPresent();
            assertThat(result.get().data().externalRef()).isEqualTo("auth0|abc123");
        }

        @Test
        @DisplayName("should return empty when external ref does not exist")
        void shouldReturnEmptyWhenNotExists() {
            // When
            var result = userRepository.findByExternalRef("auth0|nonexistent");

            // Then
            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("should return empty for null external ref")
        void shouldReturnEmptyForNull() {
            // When
            var result = userRepository.findByExternalRef(null);

            // Then
            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("saveIfAbsent")
    class SaveIfAbsent {

        @Test
        @DisplayName("should create user when external ref does not exist")
        void shouldCreateUserWhenNotExists() {
            // Given
            var profile = UserProfile.builder()
                    .externalRef("auth0|newuser")
                    .langPref("en")
                    .build();

            // When
            var result = userRepository.saveIfAbsent(profile);

            // Then
            assertThat(result.data().externalRef()).isEqualTo("auth0|newuser");
            assertThat(result.id()).isNotNull();
        }

        @Test
        @DisplayName("should return existing user when external ref already exists")
        void shouldReturnExistingOnConflict() {
            // Given - create user first
            var profile = UserProfile.builder()
                    .externalRef("auth0|existing")
                    .langPref("en")
                    .build();
            var existingUser = userRepository.save(profile);

            // When - try to create same user again
            var duplicateProfile = UserProfile.builder()
                    .externalRef("auth0|existing")
                    .langPref("fr")
                    .build();
            var result = userRepository.saveIfAbsent(duplicateProfile);

            // Then - should return existing user, not create new one
            assertThat(result.id()).isEqualTo(existingUser.id());
            assertThat(result.data().externalRef()).isEqualTo("auth0|existing");
            // Original langPref preserved (not overwritten)
            assertThat(result.data().langPref()).isEqualTo("en");
        }

        @Test
        @DisplayName("should not create duplicate users")
        void shouldNotCreateDuplicates() {
            // Given
            var profile = UserProfile.builder().externalRef("auth0|unique").build();

            // When - call saveIfAbsent twice
            userRepository.saveIfAbsent(profile);
            userRepository.saveIfAbsent(profile);

            // Then - only one user should exist
            assertThat(userRepository.count()).isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("update")
    class Update {

        @Test
        @DisplayName("should modify langPref")
        void updateShouldModifyLangPref() {
            // Given
            var user = userRepository.save(UserProfile.builder()
                    .externalRef("test|update-user")
                    .langPref("en")
                    .build());

            // When
            var updated = userRepository.update(
                    user.id(),
                    UserProfile.builder()
                            .externalRef(user.data().externalRef())
                            .langPref("es")
                            .build());

            // Then
            assertThat(updated).isPresent();
            assertThat(updated.get().data().langPref()).isEqualTo("es");
        }

        @Test
        @DisplayName("should return empty when user not found")
        void shouldReturnEmptyWhenUserNotFound() {
            // Given
            var nonExistentId = UUID.randomUUID();

            // When
            var updated = userRepository.update(
                    nonExistentId,
                    UserProfile.builder()
                            .externalRef("test|nonexistent")
                            .langPref("es")
                            .build());

            // Then
            assertThat(updated).isEmpty();
        }
    }
}
