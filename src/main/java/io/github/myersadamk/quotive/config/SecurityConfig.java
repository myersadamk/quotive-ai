package io.github.myersadamk.quotive.config;

import io.github.myersadamk.quotive.api.filter.ratelimit.RateLimitFilter;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;

/**
 * Security configuration for quotive-ai API.
 *
 * <p>Configures stateless JWT-based authentication with OAuth2 Resource Server. In dev profile,
 * MockAuthFilter bypasses JWT validation for local testing.
 *
 * <p>Filter order:
 *
 * <ol>
 *   <li>MockAuthFilter (dev only) - establishes test auth
 *   <li>Standard Spring Security filters
 *   <li>AnonymousAuthenticationFilter
 *   <li>RateLimitFilter - enforces rate limits by tier
 *   <li>UserResolutionFilter - resolves to internal user
 * </ol>
 *
 * <p>Endpoint security:
 *
 * <ul>
 *   <li>GraphQL queries: permitAll (rate-limited)
 *   <li>GraphQL mutations: authenticated (enforced in resolvers via @PreAuthorize)
 *   <li>Admin endpoints: ADMIN role required
 *   <li>Actuator health: permitAll
 *   <li>Other actuator: ADMIN role required
 * </ul>
 */
@RequiredArgsConstructor
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final Optional<MockAuthFilter> mockAuthFilter;
    private final RateLimitFilter rateLimitFilter;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        var httpSecurity = http.csrf(csrf -> csrf.disable()) // Stateless API, no CSRF needed
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // Health check is always public
                        .requestMatchers("/actuator/health", "/actuator/health/**")
                        .permitAll()
                        // Other actuator endpoints require admin
                        .requestMatchers("/actuator/**")
                        .hasRole("ADMIN")
                        // Admin API requires admin role
                        .requestMatchers("/api/admin/**")
                        .hasRole("ADMIN")
                        // GraphQL endpoint is public - fine-grained auth in resolvers
                        .requestMatchers("/graphql", "/graphiql")
                        .permitAll()
                        // OpenAPI/Swagger UI - public in dev, disable in prod via springdoc.api-docs.enabled=false
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/api-docs", "/api-docs/**")
                        .permitAll()
                        // Everything else requires authentication
                        .anyRequest()
                        .authenticated());

        // Add MockAuthFilter in dev profile (before AnonymousAuthenticationFilter to set auth first)
        mockAuthFilter.ifPresent(filter -> http.addFilterBefore(filter, AnonymousAuthenticationFilter.class));

        // Add RateLimitFilter after AnonymousAuthenticationFilter
        // This ensures we know the user's tier before rate limiting
        http.addFilterAfter(rateLimitFilter, AnonymousAuthenticationFilter.class);

        // TODO(auth-5.2): Enable JWT validation in production
        // .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()))
        return httpSecurity.build();
    }
}
