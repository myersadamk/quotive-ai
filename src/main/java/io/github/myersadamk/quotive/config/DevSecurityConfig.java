package io.github.myersadamk.quotive.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Development-only security configuration.
 *
 * <p>Creates beans that are only active in the dev profile for local testing.
 */
@Configuration
@Profile("dev")
public class DevSecurityConfig {

    /**
     * Creates MockAuthFilter bean only in dev profile.
     * This filter bypasses JWT validation and allows authentication via request headers.
     */
    @Bean
    public MockAuthFilter mockAuthFilter() {
        return new MockAuthFilter();
    }
}
