package io.github.myersadamk.quotive.api.filter.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Filter that populates MDC (Mapped Diagnostic Context) for request tracing.
 *
 * <p>Runs very early in the filter chain (before security) to ensure all logs
 * for a request include context. MDC values appear in structured logs as fields.
 *
 * <p>MDC keys set:
 * <ul>
 *   <li>{@code requestId}: Unique ID for this request (from X-Request-ID header or generated)</li>
 *   <li>{@code clientIp}: Client IP address (respects X-Forwarded-For)</li>
 *   <li>{@code userId}: Authenticated user ID (set after security filter runs, via deferred lookup)</li>
 * </ul>
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class MdcFilter extends OncePerRequestFilter {

    public static final String REQUEST_ID = "requestId";
    public static final String CLIENT_IP = "clientIp";
    public static final String USER_ID = "userId";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        try {
            // Set requestId - use header if provided, otherwise generate
            var requestId = Optional.ofNullable(request.getHeader("X-Request-ID"))
                    .filter(id -> !id.isBlank())
                    .orElseGet(() -> UUID.randomUUID().toString().substring(0, 8));
            MDC.put(REQUEST_ID, requestId);

            // Set client IP
            MDC.put(CLIENT_IP, request.getRemoteAddr());

            // Echo requestId back in response for correlation
            response.setHeader("X-Request-ID", requestId);

            log.debug("Request started: {} {}", request.getMethod(), request.getRequestURI());

            chain.doFilter(request, response);
        } finally {
            // Clean up MDC to prevent leaking to other requests (thread reuse)
            MDC.clear();
        }
    }

    /**
     * Call this after authentication to add userId to MDC.
     * Typically invoked from a filter that runs after Spring Security.
     */
    public static void setUserId(String userId) {
        if (userId != null && !userId.isBlank()) {
            MDC.put(USER_ID, userId);
        }
    }

    /**
     * Call this after authentication to add userId from SecurityContext.
     */
    public static void setUserIdFromSecurityContext() {
        Optional.ofNullable(SecurityContextHolder.getContext().getAuthentication())
                .filter(Authentication::isAuthenticated)
                .map(Authentication::getName)
                .filter(name -> !"anonymousUser".equals(name))
                .ifPresent(MdcFilter::setUserId);
    }
}
