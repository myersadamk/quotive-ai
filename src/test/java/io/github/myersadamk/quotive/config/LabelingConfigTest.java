package io.github.myersadamk.quotive.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

@DisplayName("LabelingConfig Tests")
class LabelingConfigTest {

    @Nested
    @DisplayName("Explicit Values")
    class ExplicitValues {

        @Test
        @DisplayName("Should preserve explicit values")
        void shouldPreserveExplicitValues() {
            // When
            var config = new LabelingConfig("custom-model", "v2", 50, 120, true, 120000L, 5, List.of());

            // Then
            assertThat(config.modelName()).isEqualTo("custom-model");
            assertThat(config.modelVersion()).isEqualTo("v2");
            assertThat(config.batchSize()).isEqualTo(50);
            assertThat(config.timeoutSeconds()).isEqualTo(120);
            assertThat(config.enabled()).isTrue();
            assertThat(config.jobIntervalMs()).isEqualTo(120000L);
            assertThat(config.concurrency()).isEqualTo(5);
            assertThat(config.pillars()).isEmpty();
        }

        @Test
        @DisplayName("Should default null pillars to empty list")
        void shouldDefaultNullPillarsToEmptyList() {
            // When
            var config = new LabelingConfig("model", "v1", 10, 30, true, 60000L, 1, null);

            // Then
            assertThat(config.pillars()).isNotNull().isEmpty();
        }

        @Test
        @DisplayName("Should preserve explicit pillars list")
        void shouldPreserveExplicitPillarsList() {
            // When
            var config = new LabelingConfig("model", "v1", 10, 30, true, 60000L, 1, List.of("mood", "tone"));

            // Then
            assertThat(config.pillars()).containsExactly("mood", "tone");
        }
    }

    @Nested
    @DisplayName("pillarsOrAll")
    class PillarsOrAll {

        @Test
        @DisplayName("Should return all pillars when configured list is empty")
        void shouldReturnAllPillarsWhenConfiguredListIsEmpty() {
            // Given
            var allPillars = List.of("mood", "tone", "topic");
            var config = new LabelingConfig("model", "v1", 10, 30, true, 60000L, 1, List.of());

            // When
            var result = config.pillarsOrAll(allPillars);

            // Then
            assertThat(result).containsExactly("mood", "tone", "topic");
        }

        @Test
        @DisplayName("Should return configured pillars when list is not empty")
        void shouldReturnConfiguredPillarsWhenListIsNotEmpty() {
            // Given
            var allPillars = List.of("mood", "tone", "topic");
            var config = new LabelingConfig("model", "v1", 10, 30, true, 60000L, 1, List.of("mood"));

            // When
            var result = config.pillarsOrAll(allPillars);

            // Then
            assertThat(result).containsExactly("mood");
        }
    }

    @Nested
    @SpringBootTest(classes = SpringIntegrationTest.TestConfig.class)
    @TestPropertySource(
            properties = {
                "quotive-ai.labeling.model-name=llama3.2",
                "quotive-ai.labeling.model-version=3b",
                "quotive-ai.labeling.batch-size=10",
                "quotive-ai.labeling.timeout-seconds=30",
                "quotive-ai.labeling.enabled=true",
                "quotive-ai.labeling.job-interval-ms=60000",
                "quotive-ai.labeling.concurrency=4"
            })
    @DisplayName("Spring Integration")
    class SpringIntegrationTest {

        @EnableConfigurationProperties(LabelingConfig.class)
        static class TestConfig {}

        @Autowired
        LabelingConfig config;

        @Test
        @DisplayName("Should bind all properties from YAML")
        void shouldBindAllProperties() {
            assertThat(config.modelName()).isEqualTo("llama3.2");
            assertThat(config.modelVersion()).isEqualTo("3b");
            assertThat(config.batchSize()).isEqualTo(10);
            assertThat(config.timeoutSeconds()).isEqualTo(30);
            assertThat(config.enabled()).isTrue();
            assertThat(config.jobIntervalMs()).isEqualTo(60000L);
            assertThat(config.concurrency()).isEqualTo(4);
            assertThat(config.pillars()).isEmpty();
        }
    }
}
