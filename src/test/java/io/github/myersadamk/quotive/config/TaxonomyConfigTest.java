package io.github.myersadamk.quotive.config;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.myersadamk.quotive.config.TaxonomyConfig.GrowthConfig;
import io.github.myersadamk.quotive.config.TaxonomyConfig.GrowthMode;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class TaxonomyConfigTest {

    @Nested
    class PillarConfigTest {

        @Test
        void shouldDetectUnknownFallbackWhenPresent() {
            var pillar = new TaxonomyConfig.PillarConfig(
                    "Mood", "Emotional state", null, null, List.of("calm", "energetic", "unknown"));

            assertThat(pillar.hasUnknownFallback()).isTrue();
        }

        @Test
        void shouldDetectMissingUnknownFallback() {
            var pillar = new TaxonomyConfig.PillarConfig(
                    "Mood", "Emotional state", null, null, List.of("calm", "energetic"));

            assertThat(pillar.hasUnknownFallback()).isFalse();
        }

        @Test
        void shouldValidateKnownValue() {
            var pillar = new TaxonomyConfig.PillarConfig(
                    "Mood", "Emotional state", null, null, List.of("calm", "energetic", "unknown"));

            assertThat(pillar.isValidValue("calm")).isTrue();
            assertThat(pillar.isValidValue("energetic")).isTrue();
            assertThat(pillar.isValidValue("unknown")).isTrue();
        }

        @Test
        void shouldRejectUnknownValue() {
            var pillar = new TaxonomyConfig.PillarConfig(
                    "Mood", "Emotional state", null, null, List.of("calm", "energetic", "unknown"));

            assertThat(pillar.isValidValue("invalid")).isFalse();
            assertThat(pillar.isValidValue("")).isFalse();
        }

        @Test
        void shouldHandleNullValuesGracefully() {
            var pillar = new TaxonomyConfig.PillarConfig("Mood", "Emotional state", null, null, null);

            assertThat(pillar.hasUnknownFallback()).isFalse();
            assertThat(pillar.isValidValue("calm")).isFalse();
        }

        @Test
        void shouldDefaultToFixedGrowthMode() {
            var pillar = new TaxonomyConfig.PillarConfig("Mood", "Emotional state", null, null, List.of("calm"));

            assertThat(pillar.isGrowable()).isFalse();
            assertThat(pillar.isCapped()).isFalse();
            assertThat(pillar.isUnlimited()).isFalse();
        }

        @Test
        void shouldDetectCappedGrowthMode() {
            var growth = new GrowthConfig(GrowthMode.CAPPED, 80, null);
            var pillar = new TaxonomyConfig.PillarConfig("Mood", "Emotional state", growth, null, List.of("calm"));

            assertThat(pillar.isGrowable()).isTrue();
            assertThat(pillar.isCapped()).isTrue();
            assertThat(pillar.isUnlimited()).isFalse();
        }

        @Test
        void shouldDetectUnlimitedGrowthMode() {
            var growth = new GrowthConfig(GrowthMode.UNLIMITED, null, 200);
            var pillar = new TaxonomyConfig.PillarConfig("Topic", "Subject matter", growth, null, List.of("love"));

            assertThat(pillar.isGrowable()).isTrue();
            assertThat(pillar.isCapped()).isFalse();
            assertThat(pillar.isUnlimited()).isTrue();
        }
    }

    @Nested
    class GrowthConfigTest {

        @Test
        void shouldReturnMaxValuesForCappedMode() {
            var growth = new GrowthConfig(GrowthMode.CAPPED, 80, null);

            assertThat(growth.getThresholdDenominator()).isEqualTo(80);
        }

        @Test
        void shouldReturnSoftTargetForUnlimitedMode() {
            var growth = new GrowthConfig(GrowthMode.UNLIMITED, null, 200);

            assertThat(growth.getThresholdDenominator()).isEqualTo(200);
        }

        @Test
        void shouldReturnDefaultsWhenNotSpecified() {
            var cappedNoMax = new GrowthConfig(GrowthMode.CAPPED, null, null);
            var unlimitedNoTarget = new GrowthConfig(GrowthMode.UNLIMITED, null, null);

            assertThat(cappedNoMax.getThresholdDenominator()).isEqualTo(100); // default cap
            assertThat(unlimitedNoTarget.getThresholdDenominator()).isEqualTo(200); // default soft target
        }
    }

    @Nested
    class TaxonomyConfigMethodsTest {

        @Test
        void shouldReturnPillarByName() {
            var moodPillar =
                    new TaxonomyConfig.PillarConfig("Mood", "Emotional state", null, null, List.of("calm", "unknown"));
            var tonePillar =
                    new TaxonomyConfig.PillarConfig("Tone", "Voice style", null, null, List.of("serious", "unknown"));
            var config =
                    new TaxonomyConfig("v1.0", "Test taxonomy", null, Map.of("mood", moodPillar, "tone", tonePillar));

            assertThat(config.getPillar("mood")).isEqualTo(moodPillar);
            assertThat(config.getPillar("tone")).isEqualTo(tonePillar);
            assertThat(config.getPillar("nonexistent")).isNull();
        }

        @Test
        void shouldReturnPillarCount() {
            var config = new TaxonomyConfig(
                    "v1.0",
                    "Test taxonomy",
                    null,
                    Map.of(
                            "mood", new TaxonomyConfig.PillarConfig("Mood", "", null, null, List.of("calm", "unknown")),
                            "tone",
                                    new TaxonomyConfig.PillarConfig(
                                            "Tone", "", null, null, List.of("serious", "unknown")),
                            "topic",
                                    new TaxonomyConfig.PillarConfig(
                                            "Topic", "", null, null, List.of("love", "unknown"))));

            assertThat(config.pillarCount()).isEqualTo(3);
        }

        @Test
        void shouldReturnPillarNames() {
            var config = new TaxonomyConfig(
                    "v1.0",
                    "Test taxonomy",
                    null,
                    Map.of(
                            "mood", new TaxonomyConfig.PillarConfig("Mood", "", null, null, List.of("unknown")),
                            "tone", new TaxonomyConfig.PillarConfig("Tone", "", null, null, List.of("unknown"))));

            assertThat(config.pillarNames()).containsExactlyInAnyOrder("mood", "tone");
        }

        @Test
        void shouldHandleNullPillarsGracefully() {
            var config = new TaxonomyConfig("v1.0", "Test", null, null);

            assertThat(config.pillarCount()).isEqualTo(0);
            assertThat(config.pillarNames()).isEmpty();
            assertThat(config.getPillar("mood")).isNull();
        }

        @Test
        void shouldProvideEffectiveSimilarityConfig() {
            var config = new TaxonomyConfig("v1.0", "Test", null, null);

            var similarity = config.getEffectiveSimilarityConfig();
            assertThat(similarity.getDefaultThreshold()).isEqualTo(0.82);
            assertThat(similarity.getDynamicAdjustment()).isEqualTo(0.15);
            assertThat(similarity.embeddingModel()).isEqualTo("mxbai-embed-large");
        }
    }
}
