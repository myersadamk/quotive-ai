package io.github.myersadamk.quotive.config;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TaxonomyValidatorTest {

    @Test
    void shouldPassValidationWithValidTaxonomy() {
        var config = new TaxonomyConfig(
                "v1.0",
                "Test taxonomy",
                null,
                Map.of(
                        "mood",
                        new TaxonomyConfig.PillarConfig(
                                "Mood", "Emotional state", null, null, List.of("calm", "energetic", "unknown")),
                        "tone",
                        new TaxonomyConfig.PillarConfig(
                                "Tone", "Voice style", null, null, List.of("serious", "humorous", "unknown"))));
        var validator = new TaxonomyValidator(config);

        assertThatCode(validator::validate).doesNotThrowAnyException();
    }

    @Test
    void shouldFailValidationWhenPillarMissingUnknownFallback() {
        var config = new TaxonomyConfig(
                "v1.0",
                "Test taxonomy",
                null,
                Map.of(
                        "mood",
                        new TaxonomyConfig.PillarConfig(
                                "Mood",
                                "Emotional state",
                                null,
                                null,
                                List.of("calm", "energetic")))); // missing "unknown"
        var validator = new TaxonomyValidator(config);

        assertThatThrownBy(validator::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("mood")
                .hasMessageContaining("unknown");
    }

    @Test
    void shouldFailValidationWhenPillarHasEmptyValues() {
        var config = new TaxonomyConfig(
                "v1.0",
                "Test taxonomy",
                null,
                Map.of("mood", new TaxonomyConfig.PillarConfig("Mood", "Emotional state", null, null, List.of())));
        var validator = new TaxonomyValidator(config);

        assertThatThrownBy(validator::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("mood")
                .hasMessageContaining("at least one value");
    }

    @Test
    void shouldValidateAllPillarsAndFailOnFirst() {
        // first pillar valid, second pillar missing unknown
        var config = new TaxonomyConfig(
                "v1.0",
                "Test taxonomy",
                null,
                Map.of(
                        "mood",
                        new TaxonomyConfig.PillarConfig("Mood", "", null, null, List.of("calm", "unknown")),
                        "tone",
                        new TaxonomyConfig.PillarConfig(
                                "Tone", "", null, null, List.of("serious")))); // missing unknown
        var validator = new TaxonomyValidator(config);

        assertThatThrownBy(validator::validate)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("tone");
    }
}
