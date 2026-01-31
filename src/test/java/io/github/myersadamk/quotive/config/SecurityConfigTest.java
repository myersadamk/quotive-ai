package io.github.myersadamk.quotive.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.web.SecurityFilterChain;

@SpringBootTest
@DisplayName("SecurityConfig")
class SecurityConfigTest {

    @Autowired
    SecurityFilterChain securityFilterChain;

    @Test
    @DisplayName("should create security filter chain bean")
    void shouldCreateSecurityFilterChainBean() {
        assertThat(securityFilterChain).isNotNull();
    }
}
