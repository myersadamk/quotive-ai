package io.github.myersadamk.quotive.api.filter.ratelimit;

import static net.logstash.logback.argument.StructuredArguments.keyValue;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Filter enforcing rate limits based on authentication tier.
 *
 * <p>Runs after authentication filters to determine tier. Keys:
 * <ul>
 *   <li>Anonymous: Client IP via {@code getRemoteAddr()}</li>
 *   <li>Authenticated: Principal name (Auth0 subject)</li>
 * </ul>
 *
 * <p>For production deployments behind a reverse proxy (e.g., Fly.io), configure
 * {@code server.forward-headers-strategy=native} so that {@code getRemoteAddr()}
 * returns the real client IP from trusted {@code X-Forwarded-For} headers.
 *
 * <p>Response headers (always set):
 * <ul>
 *   <li>X-RateLimit-Limit: Max requests per minute for tier</li>
 *   <li>X-RateLimit-Remaining: Tokens remaining</li>
 *   <li>Retry-After: Seconds to wait (only on 429)</li>
 * </ul>
 */
@Slf4j
@RequiredArgsConstructor
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private final RateLimitService rateLimitService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        var tier = resolveTier();
        var key = resolveKey(request, tier);
        var expensive = isExpensiveOperation(request);

        var result = rateLimitService.tryConsume(key, tier, expensive);

        // Always set rate limit headers
        response.setHeader("X-RateLimit-Limit", String.valueOf(tier.requestsPerMinute()));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(result.remainingTokens()));

        if (!result.allowed()) {
            log.info("Rate limit exceeded", keyValue("key", key), keyValue("tier", tier));
            response.setStatus(429);
            response.setHeader("Retry-After", String.valueOf(result.retryAfterSeconds()));
            response.setContentType("application/json");
            response.getWriter()
                    .write(
                            """
                    {"error": "rate_limit_exceeded", "retry_after_seconds": %d}
                    """
                                    .formatted(result.retryAfterSeconds()));
            return;
        }

        chain.doFilter(request, response);
    }

    private RateLimitTier resolveTier() {
        var auth = SecurityContextHolder.getContext().getAuthentication();

        if (auth == null || !auth.isAuthenticated()) {
            return RateLimitTier.ANONYMOUS;
        }

        if ("anonymousUser".equals(auth.getPrincipal())) {
            return RateLimitTier.ANONYMOUS;
        }

        var hasAdminRole =
                auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));

        return hasAdminRole ? RateLimitTier.ADMIN : RateLimitTier.USER;
    }

    private String resolveKey(HttpServletRequest request, RateLimitTier tier) {
        if (tier == RateLimitTier.ANONYMOUS) {
            return resolveClientIp(request);
        }
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }

    private String resolveClientIp(HttpServletRequest request) {
        // Uses getRemoteAddr() which respects server.forward-headers-strategy
        // In production behind a trusted proxy, this returns the real client IP
        // In dev/direct access, this returns the actual TCP remote address
        return request.getRemoteAddr();
    }

    private boolean isExpensiveOperation(HttpServletRequest request) {
        // TODO(auth-3.7): Parse GraphQL body to detect similarQuotes
        // For now, all operations are standard cost
        return false;
    }
}
