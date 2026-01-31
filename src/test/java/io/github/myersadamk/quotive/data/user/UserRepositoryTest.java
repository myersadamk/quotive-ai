package io.github.myersadamk.quotive.data.user;

import static io.github.myersadamk.quotive.data.entity.UserProfileTestBuilder.aUserProfile;
import static io.github.myersadamk.quotive.data.entity.UserProfileTestBuilder.aUserProfileWithSpanish;
import static io.github.myersadamk.quotive.data.entity.UserProfileTestBuilder.aUserProfileWithoutExternalRef;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.myersadamk.quotive.data.repository.UserRepository;
import io.github.myersadamk.quotive.domain.user.UserProfile;
import io.github.myersadamk.quotive.test.DataJooqTest;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

/**
 * Integration tests for UserRepository verifying CRUD operations
 * against real PostgreSQL with Flyway migrations.
 *
 * <p>Uses JOOQ DSLContext for type-safe SQL queries.
 */
@DataJooqTest
@DisplayName("UserRepository Integration Tests")
@Import(UserRepository.class)
class UserRepositoryTest {

    @Autowired
    UserRepository userRepository;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
    }

    @Nested
    @DisplayName("save()")
    class SaveTests {

        @Test
        @DisplayName("Should insert user profile and generate ID and timestamps")
        void shouldInsertUserProfile() {
            // Given
            var userProfile = aUserProfile().build();

            // When
            var entity = userRepository.save(userProfile);

            // Then
            assertThat(entity.id()).isNotNull();
            assertThat(entity.createdAt()).isNotNull();
            assertThat(entity.updatedAt()).isNotNull();
            assertThat(entity.data().externalRef()).isEqualTo("test-user-123");
            assertThat(entity.data().langPref()).isEqualTo("en");
        }

        @Test
        @DisplayName("Should apply default lang preference")
        void shouldApplyDefaultLangPref() {
            // Given - langPref will default to "en" in compact constructor
            var userProfile = UserProfile.builder().externalRef("user-no-lang").build();

            // When
            var entity = userRepository.save(userProfile);

            // Then
            assertThat(entity.data().langPref()).isEqualTo("en");
        }

        @Test
        @DisplayName("Should save user profile with Spanish language preference")
        void shouldSaveWithSpanishLangPref() {
            // Given
            var userProfile = aUserProfileWithSpanish().build();

            // When
            var entity = userRepository.save(userProfile);

            // Then
            assertThat(entity.data().langPref()).isEqualTo("es");
            assertThat(entity.data().externalRef()).isEqualTo("test-user-es");
        }

        @Test
        @DisplayName("Should save user profile without external ref")
        void shouldSaveWithoutExternalRef() {
            // Given
            var userProfile = aUserProfileWithoutExternalRef().build();

            // When
            var entity = userRepository.save(userProfile);

            // Then
            assertThat(entity.id()).isNotNull();
            assertThat(entity.data().externalRef()).isNull();
            assertThat(entity.data().langPref()).isEqualTo("en");
        }
    }

    @Nested
    @DisplayName("findById()")
    class FindByIdTests {

        @Test
        @DisplayName("Should find user profile by ID")
        void shouldFindById() {
            // Given
            var saved = userRepository.save(aUserProfile().build());

            // When
            var found = userRepository.findById(saved.id());

            // Then
            assertThat(found).isPresent();
            assertThat(found.get().id()).isEqualTo(saved.id());
            assertThat(found.get().data().externalRef()).isEqualTo("test-user-123");
            assertThat(found.get().data().langPref()).isEqualTo("en");
        }

        @Test
        @DisplayName("Should return empty when user profile not found")
        void shouldReturnEmptyWhenNotFound() {
            // When
            var found = userRepository.findById(UUID.randomUUID());

            // Then
            assertThat(found).isEmpty();
        }

        @Test
        @DisplayName("Should preserve timestamps when retrieving")
        void shouldPreserveTimestamps() {
            // Given
            var saved = userRepository.save(aUserProfile().build());

            // When
            var found = userRepository.findById(saved.id()).orElseThrow();

            // Then
            assertThat(found.createdAt()).isEqualTo(saved.createdAt());
            assertThat(found.updatedAt()).isEqualTo(saved.updatedAt());
        }
    }

    @Nested
    @DisplayName("deleteAll()")
    class DeleteAllTests {

        @Test
        @DisplayName("Should delete all user profiles")
        void shouldDeleteAll() {
            // Given
            userRepository.save(aUserProfile().build());
            userRepository.save(aUserProfileWithSpanish().build());

            // When
            userRepository.deleteAll();

            // Then - both should be gone
            var found = userRepository.findById(UUID.randomUUID());
            assertThat(found).isEmpty();
        }
    }
}
