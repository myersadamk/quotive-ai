package io.github.myersadamk.quotive.api.filter.auth;

import io.github.myersadamk.quotive.api.filter.logging.MdcFilter;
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
 * Filter that resolves the authenticated user from SecurityContext to internal user.
 *
 * <p>Runs after authentication filters. Extracts the principal name (external ref)
 * from the security context, resolves it to an internal user via
 * {@link UserResolutionService}, and stores it in {@link CurrentUserProvider}.
 */
@Slf4j
@RequiredArgsConstructor
@Component
public class UserResolutionFilter extends OncePerRequestFilter {

    private final UserResolutionService userResolutionService;
    private final CurrentUserProvider currentUserProvider;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        try {
            resolveCurrentUser();
            chain.doFilter(request, response);
        } finally {
            currentUserProvider.clear();
        }
    }

    private void resolveCurrentUser() {
        var auth = SecurityContextHolder.getContext().getAuthentication();

        if (auth == null || !auth.isAuthenticated()) {
            log.debug("No authenticated user, skipping resolution");
            return;
        }

        // Skip anonymous authentication
        if ("anonymousUser".equals(auth.getPrincipal())) {
            log.debug("Anonymous user, skipping resolution");
            return;
        }

        var externalRef = auth.getName();
        log.debug("Resolving user for external ref: {}", externalRef);

        var user = userResolutionService.resolveUser(externalRef);
        currentUserProvider.setCurrentUser(user);

        // Add userId to MDC for request tracing
        MdcFilter.setUserId(user.id().toString());

        log.debug("Resolved user ID: {}", user.id());
    }
}
