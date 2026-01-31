package io.github.myersadamk.quotive.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ContextConfiguration;

/**
 * Integration test that verifies the production taxonomy.yml loads correctly.
 *
 * <p>This test validates that Spring can bind the YAML to TaxonomyConfig records.
 * It does NOT assert on specific values (like pillar counts or thresholds) since
 * those are subject to change. For behavior tests, see TaxonomyConfigTest which
 * uses test-taxonomy.yml.
 */
@SpringBootTest
@ContextConfiguration(classes = TaxonomyConfigIntegrationTest.Config.class)
class TaxonomyConfigIntegrationTest {

    @EnableConfigurationProperties(TaxonomyConfig.class)
    static class Config {}

    @Autowired
    TaxonomyConfig taxonomyConfig;

    @Test
    void shouldLoadTaxonomySuccessfully() {
        assertThat(taxonomyConfig).isNotNull();
        assertThat(taxonomyConfig.version()).isNotBlank();
    }

    @Test
    void shouldLoadAtLeastOnePillar() {
        assertThat(taxonomyConfig.pillarCount()).isPositive();
    }

    @Test
    void shouldLoadPillarsWithValidStructure() {
        for (String pillarName : taxonomyConfig.pillarNames()) {
            var pillar = taxonomyConfig.getPillar(pillarName);

            assertThat(pillar).as("Pillar '%s' should be loadable", pillarName).isNotNull();
            assertThat(pillar.displayName())
                    .as("Pillar '%s' should have display name", pillarName)
                    .isNotBlank();
            assertThat(pillar.growth())
                    .as("Pillar '%s' should have growth config", pillarName)
                    .isNotNull();
            assertThat(pillar.values())
                    .as("Pillar '%s' should have values", pillarName)
                    .isNotEmpty();
        }
    }

    @Test
    void shouldHaveUnknownFallbackInAllPillars() {
        for (String pillarName : taxonomyConfig.pillarNames()) {
            var pillar = taxonomyConfig.getPillar(pillarName);
            assertThat(pillar.hasUnknownFallback())
                    .as("Pillar '%s' should have 'unknown' fallback", pillarName)
                    .isTrue();
        }
    }

    @Test
    void shouldLoadGlobalSimilarityConfig() {
        var similarity = taxonomyConfig.getEffectiveSimilarityConfig();

        assertThat(similarity).isNotNull();
        assertThat(similarity.embeddingModel()).isNotBlank();
        assertThat(similarity.getDefaultThreshold()).isBetween(0.0, 1.0);
    }
}
