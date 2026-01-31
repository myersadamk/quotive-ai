package io.github.myersadamk.quotive.test;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.graphql.test.tester.HttpGraphQlTester;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.test.web.servlet.client.MockMvcWebTestClient;
import org.springframework.web.context.WebApplicationContext;

/**
 * Test configuration providing a pre-authenticated HttpGraphQlTester.
 *
 * <p>Configures the tester with X-Test-User header to authenticate as a test user,
 * avoiding rate limiting issues during tests.
 */
@TestConfiguration
public class GraphQlTestConfiguration {

    /**
     * Creates an HttpGraphQlTester pre-configured with authentication.
     *
     * <p>Uses X-Test-User header which MockAuthFilter (dev profile) recognizes.
     * This ensures tests aren't rate-limited as anonymous users.
     */
    @Bean
    @org.springframework.context.annotation.Primary
    HttpGraphQlTester httpGraphQlTester(WebApplicationContext context) {
        WebTestClient client = MockMvcWebTestClient.bindToApplicationContext(context)
                .configureClient()
                .baseUrl("/graphql")
                .defaultHeader("X-Test-User", "test-user")
                .build();

        return HttpGraphQlTester.create(client);
    }
}
