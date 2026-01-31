package io.github.myersadamk.quotive.api.filter.ratelimit;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Service;

/**
 * Service managing rate limit buckets per client key.
 *
 * <p>Uses token bucket algorithm via Bucket4j. Buckets are cached in Caffeine
 * with 2-minute expiration (longer than 1-minute refill to allow bucket reuse).
 *
 * <p>Usage:
 * <pre>
 * {@code
 * var result = rateLimitService.tryConsume(clientKey, tier, isExpensive);
 * if (!result.allowed()) {
 *     return 429 with Retry-After: result.retryAfterSeconds();
 * }
 * }
 * </pre>
 */
@Service
public class RateLimitService {

    private final Cache<String, Bucket> buckets;

    public RateLimitService() {
        this.buckets = Caffeine.newBuilder()
                .expireAfterAccess(2, TimeUnit.MINUTES)
                .maximumSize(100_000)
                .build();
    }

    /**
     * Attempt to consume tokens for a request.
     *
     * @param key the rate limit key (IP for anonymous, principal name for authenticated)
     * @param tier the user's rate limit tier
     * @param expensive whether this is an expensive operation (e.g., similarity search)
     * @return the consumption result
     */
    public RateLimitResult tryConsume(String key, RateLimitTier tier, boolean expensive) {
        if (tier.isUnlimited()) {
            return RateLimitResult.allowed(tier.requestsPerMinute());
        }

        var bucket = buckets.get(key, k -> createBucket(tier));
        var tokensToConsume = expensive ? tier.expensiveOpCost() : 1;

        ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(tokensToConsume);

        if (probe.isConsumed()) {
            return RateLimitResult.allowed(probe.getRemainingTokens());
        } else {
            long waitNanos = probe.getNanosToWaitForRefill();
            long waitSeconds = Duration.ofNanos(waitNanos).toSeconds() + 1; // Round up
            return RateLimitResult.rejected(0, waitSeconds);
        }
    }

    /**
     * Get remaining tokens for a key without consuming any.
     *
     * @param key the rate limit key
     * @param tier the user's rate limit tier
     * @return remaining tokens
     */
    public long getRemainingTokens(String key, RateLimitTier tier) {
        if (tier.isUnlimited()) {
            return tier.requestsPerMinute();
        }

        var bucket = buckets.get(key, k -> createBucket(tier));
        return bucket.getAvailableTokens();
    }

    private Bucket createBucket(RateLimitTier tier) {
        return Bucket.builder()
                .addLimit(limit -> limit.capacity(tier.requestsPerMinute())
                        .refillIntervally(tier.requestsPerMinute(), Duration.ofMinutes(1)))
                .build();
    }

    /**
     * Result of a rate limit check.
     *
     * @param allowed whether the request is allowed
     * @param remainingTokens tokens remaining after this request
     * @param retryAfterSeconds seconds to wait before retrying (0 if allowed)
     */
    public record RateLimitResult(boolean allowed, long remainingTokens, long retryAfterSeconds) {

        public static RateLimitResult allowed(long remainingTokens) {
            return new RateLimitResult(true, remainingTokens, 0);
        }

        public static RateLimitResult rejected(long remainingTokens, long retryAfterSeconds) {
            return new RateLimitResult(false, remainingTokens, retryAfterSeconds);
        }
    }
}
