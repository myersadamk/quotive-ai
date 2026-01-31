package io.github.myersadamk.quotive.api.filter.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("RateLimitService")
class RateLimitServiceTest {

    RateLimitService service;

    @BeforeEach
    void setUp() {
        service = new RateLimitService();
    }

    @Nested
    @DisplayName("tryConsume")
    class TryConsume {

        @Test
        @DisplayName("should allow request within limit for anonymous")
        void shouldAllowRequestWithinLimit() {
            // When
            var result = service.tryConsume("192.168.1.1", RateLimitTier.ANONYMOUS, false);

            // Then
            assertThat(result.allowed()).isTrue();
            assertThat(result.remainingTokens()).isEqualTo(19);
        }

        @Test
        @DisplayName("should reject request exceeding limit for anonymous")
        void shouldRejectRequestExceedingLimit() {
            // Given - exhaust all 20 tokens
            for (int i = 0; i < 20; i++) {
                service.tryConsume("192.168.1.2", RateLimitTier.ANONYMOUS, false);
            }

            // When - 21st request
            var result = service.tryConsume("192.168.1.2", RateLimitTier.ANONYMOUS, false);

            // Then
            assertThat(result.allowed()).isFalse();
            assertThat(result.remainingTokens()).isZero();
            assertThat(result.retryAfterSeconds()).isGreaterThan(0);
        }

        @Test
        @DisplayName("should consume multiple tokens for expensive operations")
        void shouldConsumeMultipleTokensForExpensiveOps() {
            // When - expensive op costs 4 tokens for anonymous
            var result = service.tryConsume("192.168.1.3", RateLimitTier.ANONYMOUS, true);

            // Then
            assertThat(result.allowed()).isTrue();
            assertThat(result.remainingTokens()).isEqualTo(16); // 20 - 4 = 16
        }

        @Test
        @DisplayName("should always allow admin requests")
        void shouldAlwaysAllowAdminRequests() {
            // When
            var result = service.tryConsume("admin-user", RateLimitTier.ADMIN, true);

            // Then
            assertThat(result.allowed()).isTrue();
        }

        @Test
        @DisplayName("should track different keys independently")
        void shouldTrackDifferentKeysIndependently() {
            // Given - exhaust key1
            for (int i = 0; i < 20; i++) {
                service.tryConsume("key1", RateLimitTier.ANONYMOUS, false);
            }

            // When - key2 should still have tokens
            var result = service.tryConsume("key2", RateLimitTier.ANONYMOUS, false);

            // Then
            assertThat(result.allowed()).isTrue();
        }
    }

    @Nested
    @DisplayName("getRemainingTokens")
    class GetRemainingTokens {

        @Test
        @DisplayName("should return full bucket for new key")
        void shouldReturnFullBucketForNewKey() {
            // When
            var remaining = service.getRemainingTokens("new-key", RateLimitTier.USER);

            // Then
            assertThat(remaining).isEqualTo(100);
        }

        @Test
        @DisplayName("should return current tokens after consumption")
        void shouldReturnCurrentTokensAfterConsumption() {
            // Given
            service.tryConsume("test-key", RateLimitTier.USER, false);
            service.tryConsume("test-key", RateLimitTier.USER, false);

            // When
            var remaining = service.getRemainingTokens("test-key", RateLimitTier.USER);

            // Then
            assertThat(remaining).isEqualTo(98);
        }
    }
}
