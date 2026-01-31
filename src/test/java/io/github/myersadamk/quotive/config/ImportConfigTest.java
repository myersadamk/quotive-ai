package io.github.myersadamk.quotive.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
@DisplayName("ImportConfig")
class ImportConfigTest {

    @Autowired
    ImportConfig config;

    @Nested
    @DisplayName("default configuration")
    class DefaultConfiguration {

        @Test
        @DisplayName("should load chunk size from application.yml")
        void shouldLoadChunkSize() {
            assertThat(config.chunkSize()).isEqualTo(1000);
        }
    }

    @Nested
    @DisplayName("default values")
    class DefaultValues {

        @Test
        @DisplayName("should default chunk size to 1000 when not configured")
        void shouldDefaultChunkSize() {
            // Given: config with zero/negative value
            var configWithZero = new ImportConfig(0);
            var configWithNegative = new ImportConfig(-1);

            // Then: defaults to 1000
            assertThat(configWithZero.chunkSize()).isEqualTo(1000);
            assertThat(configWithNegative.chunkSize()).isEqualTo(1000);
        }

        @Test
        @DisplayName("should preserve positive chunk size")
        void shouldPreservePositiveChunkSize() {
            var config = new ImportConfig(500);
            assertThat(config.chunkSize()).isEqualTo(500);
        }
    }
}
