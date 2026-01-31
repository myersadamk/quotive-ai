package io.github.myersadamk.quotive.test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Provides a fixed clock for deterministic time-based testing.
 *
 * <p>Import this configuration in any test that needs predictable timestamps:
 * <pre>{@code
 * @SpringBootTest
 * @Import(ClockTestConfiguration.class)
 * class MyTest {
 *     @Autowired Clock clock;
 * }
 * }</pre>
 */
@TestConfiguration
public class ClockTestConfiguration {

    public static final Instant TEST_TIME = Instant.parse("2025-01-01T00:00:00Z");

    @Bean
    public Clock clock() {
        return Clock.fixed(TEST_TIME, ZoneOffset.UTC);
    }
}
