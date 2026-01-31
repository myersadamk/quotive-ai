package io.github.myersadamk.quotive.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Mock authentication filter for local development.
 *
 * <p>When active (dev profile), this filter allows header-based authentication for testing. By
 * default, requests without auth headers remain anonymous. Use headers to authenticate:
 *
 * <ul>
 *   <li>{@code X-Test-User}: Username to authenticate as
 *   <li>{@code X-Test-Role}: Role to assign (optional, defaults to "user")
 * </ul>
 *
 * <p>Example usage:
 *
 * <pre>
 * # Anonymous (no headers)
 * curl http://localhost:8080/graphql
 *
 * # Authenticate as user
 * curl -H "X-Test-User: alice" http://localhost:8080/graphql
 *
 * # Authenticate as admin
 * curl -H "X-Test-User: admin" -H "X-Test-Role: admin" http://localhost:8080/api/admin/metrics
 * </pre>
 *
 * <p><strong>Security:</strong> Only active in dev profile. Never enable in production.
 */
@Slf4j
public class MockAuthFilter extends OncePerRequestFilter {

    static final String TEST_USER_HEADER = "X-Test-User";
    static final String TEST_ROLE_HEADER = "X-Test-Role";
    static final String DEFAULT_ROLE = "user";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        var testUser = request.getHeader(TEST_USER_HEADER);

        // No X-Test-User header → remain anonymous
        if (testUser == null || testUser.isBlank()) {
            log.debug("MockAuthFilter: {} as anonymous (no X-Test-User)", request.getRequestURI());
            chain.doFilter(request, response);
            return;
        }

        // X-Test-User provided → authenticate as that user
        var testRole = request.getHeader(TEST_ROLE_HEADER);
        var role = (testRole != null && !testRole.isBlank()) ? testRole : DEFAULT_ROLE;

        log.debug("MockAuthFilter: {} as {} with role {}", request.getRequestURI(), testUser, role);

        var authorities = buildAuthorities(role);
        var auth = new TestingAuthenticationToken(testUser, null, authorities);
        auth.setAuthenticated(true);
        SecurityContextHolder.getContext().setAuthentication(auth);

        try {
            chain.doFilter(request, response);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    List<GrantedAuthority> buildAuthorities(String role) {
        var authorities = new ArrayList<GrantedAuthority>();

        // Add role
        authorities.add(new SimpleGrantedAuthority("ROLE_" + role.toUpperCase()));

        // Add scopes based on role
        authorities.add(new SimpleGrantedAuthority("SCOPE_read:quotes"));

        if (role.equalsIgnoreCase("user") || role.equalsIgnoreCase("admin")) {
            authorities.add(new SimpleGrantedAuthority("SCOPE_write:preferences"));
        }

        if (role.equalsIgnoreCase("admin")) {
            authorities.add(new SimpleGrantedAuthority("SCOPE_admin:quotes"));
        }

        return authorities;
    }
}
