package io.github.myersadamk.quotive.api.filter.ratelimit;

/**
 * Rate limiting tiers based on authentication status.
 *
 * <p>Tiers determine how many requests a user can make per minute.
 * Expensive operations (like similarity search) cost multiple tokens.
 *
 * <p>Token economy:
 * <ul>
 *   <li>ANONYMOUS: 20 tokens/min, expensive ops cost 4 → ~5 expensive ops/min</li>
 *   <li>USER: 100 tokens/min, expensive ops cost 5 → ~20 expensive ops/min</li>
 *   <li>ADMIN: unlimited</li>
 * </ul>
 */
public enum RateLimitTier {
    ANONYMOUS(20, 4),
    USER(100, 5),
    ADMIN(Long.MAX_VALUE, 1);

    private final long requestsPerMinute;
    private final int expensiveOpCost;

    RateLimitTier(long requestsPerMinute, int expensiveOpCost) {
        this.requestsPerMinute = requestsPerMinute;
        this.expensiveOpCost = expensiveOpCost;
    }

    public long requestsPerMinute() {
        return requestsPerMinute;
    }

    public int expensiveOpCost() {
        return expensiveOpCost;
    }

    public boolean isUnlimited() {
        return this == ADMIN;
    }
}
