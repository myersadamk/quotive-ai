package io.github.myersadamk.quotive.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@DisplayName("MockAuthFilter")
class MockAuthFilterTest {

    @Autowired
    MockMvc mockMvc;

    @Nested
    @DisplayName("when X-Test-User header is present")
    class WhenTestUserHeaderPresent {

        @Test
        @DisplayName("should authenticate user with USER role by default")
        void shouldAuthenticateUserWithUserRole() throws Exception {
            mockMvc.perform(get("/actuator/health").header("X-Test-User", "alice"))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("should authenticate user with ADMIN role when X-Test-Role is admin")
        void shouldAuthenticateWithAdminRole() throws Exception {
            mockMvc.perform(get("/actuator/info")
                            .header("X-Test-User", "admin-user")
                            .header("X-Test-Role", "admin"))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("should reject admin endpoint for user role")
        void shouldRejectAdminEndpointForUserRole() throws Exception {
            mockMvc.perform(get("/actuator/info").header("X-Test-User", "regular-user"))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("when X-Test-User header is absent")
    class WhenTestUserHeaderAbsent {

        @Test
        @DisplayName("should allow anonymous access to public endpoints")
        void shouldAllowAnonymousAccessToPublicEndpoints() throws Exception {
            mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
        }

        @Test
        @DisplayName("should remain anonymous and reject protected endpoints")
        void shouldRemainAnonymousAndRejectProtectedEndpoints() throws Exception {
            // No headers = anonymous (no auto-authentication)
            // Anonymous users lack ADMIN role → 403 Forbidden
            mockMvc.perform(get("/actuator/info")).andExpect(status().isForbidden());
        }
    }
}
