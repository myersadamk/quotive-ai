package io.github.myersadamk.quotive.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

@DisplayName("EmbeddingConfig Tests")
class EmbeddingConfigTest {

    @Test
    @DisplayName("Should preserve explicit values")
    void shouldPreserveExplicitValues() {
        // When
        var config = new EmbeddingConfig("custom-model", "v2", 512, 20, 90, 120000L);

        // Then
        assertThat(config.modelName()).isEqualTo("custom-model");
        assertThat(config.modelVersion()).isEqualTo("v2");
        assertThat(config.dimensions()).isEqualTo(512);
        assertThat(config.batchSize()).isEqualTo(20);
        assertThat(config.timeoutSeconds()).isEqualTo(90);
        assertThat(config.jobIntervalMs()).isEqualTo(120000L);
    }

    @Nested
    @SpringBootTest(classes = SpringIntegrationTest.TestConfig.class)
    @TestPropertySource(
            properties = {
                "quotive-ai.embedding.model-name=mxbai-embed-large",
                "quotive-ai.embedding.model-version=v1",
                "quotive-ai.embedding.dimensions=1024",
                "quotive-ai.embedding.batch-size=10",
                "quotive-ai.embedding.timeout-seconds=60",
                "quotive-ai.embedding.job-interval-ms=60000"
            })
    @DisplayName("Spring Integration")
    class SpringIntegrationTest {

        @EnableConfigurationProperties(EmbeddingConfig.class)
        static class TestConfig {}

        @Autowired
        EmbeddingConfig config;

        @Test
        @DisplayName("Should bind all properties from YAML")
        void shouldBindAllProperties() {
            assertThat(config.modelName()).isEqualTo("mxbai-embed-large");
            assertThat(config.modelVersion()).isEqualTo("v1");
            assertThat(config.dimensions()).isEqualTo(1024);
            assertThat(config.batchSize()).isEqualTo(10);
            assertThat(config.timeoutSeconds()).isEqualTo(60);
            assertThat(config.jobIntervalMs()).isEqualTo(60000L);
        }
    }
}
