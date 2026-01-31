package io.github.myersadamk.quotive.test;

import io.github.myersadamk.quotive.test.testcontainers.PostgresContainer;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.context.ImportTestcontainers;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.Transactional;

/**
 * One-stop test annotation for jOOQ data layer tests with minimal context.
 *
 * <p>Provides:
 * <ul>
 *   <li>Minimal Spring context (auto-configuration only)</li>
 *   <li>PostgreSQL testcontainer with pgvector (via {@link PostgresContainer})</li>
 *   <li>Auto-configured datasource (via {@code @ServiceConnection})</li>
 *   <li>Fixed test clock (via {@link ClockTestConfiguration})</li>
 *   <li>Transaction rollback after each test (via {@code @Transactional})</li>
 *   <li>jOOQ DSLContext and related beans</li>
 * </ul>
 *
 * <p>Usage:
 * <pre>{@code
 * @DataJooqTest
 * @Import(MyRepository.class)
 * class MyRepositoryTest {
 *     @Autowired DSLContext dsl;
 *     @Autowired MyRepository repository;
 * }
 * }</pre>
 *
 * @see RestIntegrationTest for full-context tests with MockMvc
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Inherited
@SpringBootTest(classes = DataJooqTest.Config.class)
@ImportTestcontainers(PostgresContainer.class)
@Transactional
public @interface DataJooqTest {

    /** Minimal Spring Boot configuration for data layer tests. */
    @SpringBootConfiguration
    @EnableAutoConfiguration
    @EnableTransactionManagement
    @Import(ClockTestConfiguration.class)
    class Config {}
}
