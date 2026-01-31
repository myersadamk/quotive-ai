package io.github.myersadamk.quotive.test.testcontainers;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Singleton Testcontainers PostgreSQL instance shared across all tests.
 *
 * <p>Uses pgvector image and withReuse(true) to minimize startup costs.
 * All tests that need Postgres should reference this singleton instead of
 * creating their own containers.
 *
 * <h2>Usage</h2>
 * <pre>
 * // In tests - implement TestWithPostgres or use @WithTestPostgres
 * public class MyTest implements TestWithPostgres {
 *     // Container automatically available
 * }
 * </pre>
 *
 * <h2>Configuration</h2>
 * <ul>
 *   <li>Image: pgvector/pgvector:pg16</li>
 *   <li>Database: quoteiq_test</li>
 *   <li>User: test / test</li>
 *   <li>Reuse: enabled (set testcontainers.reuse.enable=true in ~/.testcontainers.properties)</li>
 * </ul>
 */
public final class PostgresContainer {
    private PostgresContainer() {}

    @ServiceConnection
    public static final PostgreSQLContainer<?> INSTANCE = new PostgreSQLContainer<>("pgvector/pgvector:pg16")
            .withDatabaseName("quoteiq_test")
            .withUsername("test")
            .withPassword("test")
            .withReuse(true);

    static {
        INSTANCE.start();
    }
}
