package io.github.myersadamk.quotive.api.filter.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("RateLimitTier")
class RateLimitTierTest {

    @Nested
    @DisplayName("ANONYMOUS tier")
    class AnonymousTier {

        @Test
        @DisplayName("should have 20 requests per minute")
        void shouldHave20RequestsPerMinute() {
            assertThat(RateLimitTier.ANONYMOUS.requestsPerMinute()).isEqualTo(20);
        }

        @Test
        @DisplayName("should have expensive operation cost of 4")
        void shouldHaveExpensiveOpCostOf4() {
            // 20 tokens / 4 cost = 5 expensive ops allowed
            assertThat(RateLimitTier.ANONYMOUS.expensiveOpCost()).isEqualTo(4);
        }

        @Test
        @DisplayName("should not be unlimited")
        void shouldNotBeUnlimited() {
            assertThat(RateLimitTier.ANONYMOUS.isUnlimited()).isFalse();
        }
    }

    @Nested
    @DisplayName("USER tier")
    class UserTier {

        @Test
        @DisplayName("should have 100 requests per minute")
        void shouldHave100RequestsPerMinute() {
            assertThat(RateLimitTier.USER.requestsPerMinute()).isEqualTo(100);
        }

        @Test
        @DisplayName("should have expensive operation cost of 5")
        void shouldHaveExpensiveOpCostOf5() {
            // 100 tokens / 5 cost = 20 expensive ops allowed
            assertThat(RateLimitTier.USER.expensiveOpCost()).isEqualTo(5);
        }

        @Test
        @DisplayName("should not be unlimited")
        void shouldNotBeUnlimited() {
            assertThat(RateLimitTier.USER.isUnlimited()).isFalse();
        }
    }

    @Nested
    @DisplayName("ADMIN tier")
    class AdminTier {

        @Test
        @DisplayName("should be unlimited")
        void shouldBeUnlimited() {
            assertThat(RateLimitTier.ADMIN.isUnlimited()).isTrue();
        }
    }
}
