package io.github.myersadamk.quotive.test;

import io.github.myersadamk.quotive.test.testcontainers.PostgresContainer;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.context.ImportTestcontainers;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * One-stop test annotation for REST integration tests with full application context.
 *
 * <p>Provides:
 * <ul>
 *   <li>Full Spring Boot application context</li>
 *   <li>MockMvc for HTTP request testing</li>
 *   <li>PostgreSQL testcontainer with pgvector (via {@link PostgresContainer})</li>
 *   <li>Auto-configured datasource (via {@code @ServiceConnection})</li>
 *   <li>Fixed test clock (via {@link ClockTestConfiguration})</li>
 *   <li>Transaction rollback after each test (via {@code @Transactional})</li>
 *   <li>Dev profile active (enables MockAuthFilter for X-Test-User header)</li>
 * </ul>
 *
 * <p>Usage:
 * <pre>{@code
 * @RestIntegrationTest
 * class MyControllerTest {
 *     @Autowired MockMvc mockMvc;
 *
 *     @Test
 *     void shouldHandleRequest() throws Exception {
 *         mockMvc.perform(get("/api/resource")
 *                 .header("X-Test-User", "test-user"))
 *             .andExpect(status().isOk());
 *     }
 * }
 * }</pre>
 *
 * @see DataJooqTest for minimal-context data layer tests
 * @see GraphQlIntegrationTest for GraphQL-specific tests
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Inherited
@SpringBootTest
@AutoConfigureMockMvc
@Import(ClockTestConfiguration.class)
@ImportTestcontainers(PostgresContainer.class)
@ActiveProfiles("dev")
@Transactional
public @interface RestIntegrationTest {}
