package io.github.myersadamk.quotive.api.filter.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
@DisplayName("Rate Limit Integration")
class RateLimitIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Nested
    @DisplayName("anonymous requests")
    class AnonymousRequests {

        @Test
        @DisplayName("should include rate limit headers")
        void shouldIncludeRateLimitHeaders() throws Exception {
            mockMvc.perform(get("/actuator/health"))
                    .andExpect(status().isOk())
                    .andExpect(header().exists("X-RateLimit-Limit"))
                    .andExpect(header().exists("X-RateLimit-Remaining"))
                    .andExpect(header().string("X-RateLimit-Limit", "20"));
        }

        @Test
        @DisplayName("should decrement remaining tokens")
        void shouldDecrementRemainingTokens() throws Exception {
            // Use unique IP via X-Forwarded-For to get fresh bucket
            var result1 = mockMvc.perform(get("/actuator/health").header("X-Forwarded-For", "10.0.0.1"))
                    .andExpect(status().isOk())
                    .andReturn();

            var result2 = mockMvc.perform(get("/actuator/health").header("X-Forwarded-For", "10.0.0.1"))
                    .andExpect(status().isOk())
                    .andReturn();

            var remaining1 = Integer.parseInt(result1.getResponse().getHeader("X-RateLimit-Remaining"));
            var remaining2 = Integer.parseInt(result2.getResponse().getHeader("X-RateLimit-Remaining"));

            assertThat(remaining2).isEqualTo(remaining1 - 1);
        }

        @Test
        @DisplayName("should return 429 when limit exceeded")
        void shouldReturn429WhenLimitExceeded() throws Exception {
            // Use unique IP for this test
            var clientIp = "10.0.0.2";

            // Exhaust 20 anonymous tokens
            for (int i = 0; i < 20; i++) {
                mockMvc.perform(get("/actuator/health").header("X-Forwarded-For", clientIp))
                        .andExpect(status().isOk());
            }

            // 21st request should fail
            mockMvc.perform(get("/actuator/health").header("X-Forwarded-For", clientIp))
                    .andExpect(status().isTooManyRequests())
                    .andExpect(header().exists("Retry-After"));
        }
    }

    @Nested
    @DisplayName("authenticated requests")
    class AuthenticatedRequests {

        @Test
        @DisplayName("should use USER tier with higher limit")
        void shouldUseUserTierWithHigherLimit() throws Exception {
            mockMvc.perform(get("/actuator/health").header("X-Test-User", "rate-test-user"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("X-RateLimit-Limit", "100"));
        }

        @Test
        @DisplayName("should use principal name as key")
        void shouldUsePrincipalNameAsKey() throws Exception {
            // Make requests with same user - should share bucket
            mockMvc.perform(get("/actuator/health").header("X-Test-User", "shared-bucket-user"))
                    .andExpect(status().isOk());

            var result = mockMvc.perform(get("/actuator/health").header("X-Test-User", "shared-bucket-user"))
                    .andExpect(status().isOk())
                    .andReturn();

            var remaining = Integer.parseInt(result.getResponse().getHeader("X-RateLimit-Remaining"));
            assertThat(remaining).isEqualTo(98); // 100 - 2
        }
    }

    @Nested
    @DisplayName("admin requests")
    class AdminRequests {

        @Test
        @DisplayName("should have unlimited tier")
        void shouldHaveUnlimitedTier() throws Exception {
            mockMvc.perform(get("/actuator/health")
                            .header("X-Test-User", "admin-rate-test")
                            .header("X-Test-Role", "admin"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("X-RateLimit-Limit", String.valueOf(Long.MAX_VALUE)));
        }
    }
}
