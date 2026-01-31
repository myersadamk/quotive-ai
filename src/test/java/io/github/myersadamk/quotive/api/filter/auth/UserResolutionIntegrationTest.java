package io.github.myersadamk.quotive.api.filter.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.myersadamk.quotive.data.repository.UserRepository;
import io.github.myersadamk.quotive.test.RestIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Integration test for user resolution flow.
 *
 * <p>Tests end-to-end flow: MockAuthFilter -> UserResolutionFilter -> JIT provisioning.
 *
 * <p>Uses dev profile to activate MockAuthFilter which accepts X-Test-User header.
 */
@RestIntegrationTest
@DisplayName("User Resolution Integration")
class UserResolutionIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UserRepository userRepository;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
    }

    @Nested
    @DisplayName("JIT Provisioning")
    class JitProvisioning {

        @Test
        @DisplayName("should create user on first authenticated request")
        void shouldCreateUserOnFirstRequest() throws Exception {
            // Given - no existing user with this external ref
            var externalRef = "auth0|newuser123";
            assertThat(userRepository.findByExternalRef(externalRef)).isEmpty();

            // When - first request with X-Test-User
            mockMvc.perform(get("/actuator/health").header("X-Test-User", externalRef))
                    .andExpect(status().isOk());

            // Then - user should be created with default preferences
            var user = userRepository.findByExternalRef(externalRef);
            assertThat(user).isPresent();
            assertThat(user.get().data().externalRef()).isEqualTo(externalRef);
            assertThat(user.get().data().langPref()).isEqualTo("en");
        }

        @Test
        @DisplayName("should reuse existing user on subsequent requests")
        void shouldReuseExistingUser() throws Exception {
            // Given - first request creates user
            var externalRef = "auth0|existing";
            mockMvc.perform(get("/actuator/health").header("X-Test-User", externalRef))
                    .andExpect(status().isOk());

            var firstUser = userRepository.findByExternalRef(externalRef);
            assertThat(firstUser).isPresent();
            var firstUserId = firstUser.get().id();

            // When - second request with same external ref
            mockMvc.perform(get("/actuator/health").header("X-Test-User", externalRef))
                    .andExpect(status().isOk());

            // Then - same user ID should be returned (no duplicate created)
            var secondUser = userRepository.findByExternalRef(externalRef);
            assertThat(secondUser).isPresent();
            assertThat(secondUser.get().id()).isEqualTo(firstUserId);
        }
    }

    @Nested
    @DisplayName("Anonymous Requests")
    class AnonymousRequests {

        @Test
        @DisplayName("should not create user for anonymous requests")
        void shouldNotCreateUserForAnonymous() throws Exception {
            // Given - count users before request
            var countBefore = userRepository.count();

            // When - anonymous request (no X-Test-User header)
            mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());

            // Then - no user created
            assertThat(userRepository.count()).isEqualTo(countBefore);
        }

        @Test
        @DisplayName("should not create user when X-Test-User header is empty")
        void shouldNotCreateUserWhenHeaderEmpty() throws Exception {
            // Given - count users before request
            var countBefore = userRepository.count();

            // When - request with empty X-Test-User header
            mockMvc.perform(get("/actuator/health").header("X-Test-User", "")).andExpect(status().isOk());

            // Then - no user created for empty header
            assertThat(userRepository.count()).isEqualTo(countBefore);
        }
    }

    @Nested
    @DisplayName("Different Users")
    class DifferentUsers {

        @Test
        @DisplayName("should create separate users for different external refs")
        void shouldCreateSeparateUsersForDifferentExternalRefs() throws Exception {
            // When - two different users authenticate
            mockMvc.perform(get("/actuator/health").header("X-Test-User", "auth0|user1"))
                    .andExpect(status().isOk());

            mockMvc.perform(get("/actuator/health").header("X-Test-User", "auth0|user2"))
                    .andExpect(status().isOk());

            // Then - both users should exist with different IDs
            var user1 = userRepository.findByExternalRef("auth0|user1");
            var user2 = userRepository.findByExternalRef("auth0|user2");

            assertThat(user1).isPresent();
            assertThat(user2).isPresent();
            assertThat(user1.get().id()).isNotEqualTo(user2.get().id());
        }
    }
}
