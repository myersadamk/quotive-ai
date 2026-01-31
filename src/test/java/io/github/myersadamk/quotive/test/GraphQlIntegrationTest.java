package io.github.myersadamk.quotive.test;

import io.github.myersadamk.quotive.test.testcontainers.PostgresContainer;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.autoconfigure.graphql.tester.AutoConfigureHttpGraphQlTester;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.context.ImportTestcontainers;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * One-stop test annotation for GraphQL integration tests.
 *
 * <p>Provides:
 * <ul>
 *   <li>Full Spring Boot context with GraphQL auto-configuration</li>
 *   <li>PostgreSQL testcontainer with pgvector (via {@link PostgresContainer})</li>
 *   <li>HttpGraphQlTester for executing queries and mutations over HTTP</li>
 *   <li>Dev profile with MockAuthFilter (use X-Test-User header for auth)</li>
 *   <li>Fixed test clock (via {@link ClockTestConfiguration})</li>
 *   <li>Transaction rollback after each test</li>
 * </ul>
 *
 * <p>Authentication example:
 * <pre>{@code
 * graphQlTester
 *     .mutate()
 *     .header("X-Test-User", "auth0|test-user")
 *     .build()
 *     .document(mutation)
 *     .execute();
 * }</pre>
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Inherited
@SpringBootTest
@Import({ClockTestConfiguration.class, GraphQlTestConfiguration.class})
@ImportTestcontainers(PostgresContainer.class)
@ActiveProfiles("dev")
@AutoConfigureHttpGraphQlTester
@Transactional
public @interface GraphQlIntegrationTest {}
