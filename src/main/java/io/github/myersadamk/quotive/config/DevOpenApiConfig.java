package io.github.myersadamk.quotive.config;

import io.swagger.v3.oas.models.parameters.Parameter;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Development-only OpenAPI configuration.
 *
 * <p>Adds X-Test-User and X-Test-Role headers to all REST endpoints in Swagger UI for convenient
 * local testing. Headers have sensible defaults (admin user with admin role).
 *
 * <p><strong>Only active in dev profile.</strong>
 */
@Configuration
@Profile("dev")
public class DevOpenApiConfig {

    /**
     * Adds test authentication headers to all operations in Swagger UI.
     *
     * <p>Default values provide admin access for convenient testing of all endpoints.
     */
    @Bean
    OperationCustomizer testAuthHeadersCustomizer() {
        return (operation, handlerMethod) -> {
            operation.addParametersItem(new Parameter()
                    .in("header")
                    .name("X-Test-User")
                    .description("Test user identity (leave empty for anonymous)")
                    .required(false)
                    .example("dev-admin"));

            operation.addParametersItem(new Parameter()
                    .in("header")
                    .name("X-Test-Role")
                    .description("Test user role: user, admin (default: user)")
                    .required(false)
                    .example("admin"));

            return operation;
        };
    }
}
