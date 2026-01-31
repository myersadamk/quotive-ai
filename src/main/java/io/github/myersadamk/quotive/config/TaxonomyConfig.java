package io.github.myersadamk.quotive.config;

import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.lang.Nullable;

/**
 * Configuration record representing the quote enrichment taxonomy.
 * Bound from taxonomy.yml via Spring Boot's {@code @ConfigurationProperties}.
 *
 * <p>The taxonomy defines 22 orthogonal pillars for quote enrichment,
 * each with configurable growth behavior and semantic similarity thresholds.
 */
@ConfigurationProperties(prefix = "taxonomy")
public record TaxonomyConfig(
        String version, String description, @Nullable SimilarityConfig similarity, Map<String, PillarConfig> pillars) {

    /**
     * Global similarity configuration for semantic deduplication.
     */
    public record SimilarityConfig(String embeddingModel, Double defaultThreshold, Double dynamicAdjustment) {

        public SimilarityConfig {
            if (embeddingModel == null) embeddingModel = "mxbai-embed-large";
            if (defaultThreshold == null) defaultThreshold = 0.82;
            if (dynamicAdjustment == null) dynamicAdjustment = 0.15;
        }

        public double getDefaultThreshold() {
            return defaultThreshold != null ? defaultThreshold : 0.82;
        }

        public double getDynamicAdjustment() {
            return dynamicAdjustment != null ? dynamicAdjustment : 0.15;
        }
    }

    /**
     * Growth mode for a pillar's vocabulary.
     */
    public enum GrowthMode {
        /** Vocabulary is fixed; no new values accepted. */
        FIXED,
        /** Vocabulary grows up to a cap; dedupe keeps it near target. */
        CAPPED,
        /** Vocabulary grows without hard limit; dedupe uses soft target. */
        UNLIMITED
    }

    /**
     * Growth configuration for a pillar.
     */
    public record GrowthConfig(GrowthMode mode, @Nullable Integer maxValues, @Nullable Integer softTarget) {

        public GrowthConfig {
            if (mode == null) mode = GrowthMode.FIXED;
        }

        /**
         * Get the denominator for threshold calculation.
         * For CAPPED: the hard cap. For UNLIMITED: the soft target.
         */
        public int getThresholdDenominator() {
            return switch (mode) {
                case CAPPED -> maxValues != null ? maxValues : 100;
                case UNLIMITED -> softTarget != null ? softTarget : 200;
                case FIXED -> 1;
            };
        }
    }

    /**
     * Per-pillar similarity threshold override.
     */
    public record PillarSimilarityConfig(Double baseThreshold) {

        public double getBaseThreshold(double defaultValue) {
            return baseThreshold != null ? baseThreshold : defaultValue;
        }
    }

    /**
     * Configuration for a single pillar in the taxonomy.
     */
    public record PillarConfig(
            String displayName,
            String description,
            @Nullable GrowthConfig growth,
            @Nullable PillarSimilarityConfig similarity,
            List<String> values) {

        public PillarConfig {
            if (growth == null) growth = new GrowthConfig(GrowthMode.FIXED, null, null);
        }

        /**
         * Whether this pillar can accept new values from LLM suggestions.
         * True for CAPPED and UNLIMITED modes.
         */
        public boolean isGrowable() {
            return growth != null && growth.mode() != GrowthMode.FIXED;
        }

        /**
         * Whether this pillar has a hard cap on vocabulary size.
         */
        public boolean isCapped() {
            return growth != null && growth.mode() == GrowthMode.CAPPED;
        }

        /**
         * Whether this pillar grows without limit (but uses soft target for thresholds).
         */
        public boolean isUnlimited() {
            return growth != null && growth.mode() == GrowthMode.UNLIMITED;
        }

        /**
         * Check if this pillar has an "unknown" value for graceful fallback.
         */
        public boolean hasUnknownFallback() {
            return values != null && values.contains("unknown");
        }

        /**
         * Check if a value is valid for this pillar (in seed config).
         */
        public boolean isValidValue(String value) {
            return values != null && values.contains(value);
        }
    }

    /**
     * Get a specific pillar configuration by name.
     *
     * @param pillarName the pillar name (e.g., "mood", "tone")
     * @return the pillar configuration, or null if not found
     */
    public PillarConfig getPillar(String pillarName) {
        return pillars != null ? pillars.get(pillarName) : null;
    }

    /**
     * Get the total number of pillars in the taxonomy.
     */
    public int pillarCount() {
        return pillars != null ? pillars.size() : 0;
    }

    /**
     * Get all pillar names in the taxonomy.
     */
    public List<String> pillarNames() {
        return pillars != null ? List.copyOf(pillars.keySet()) : List.of();
    }

    /**
     * Get the effective similarity config, with defaults if not specified.
     */
    public SimilarityConfig getEffectiveSimilarityConfig() {
        return similarity != null ? similarity : new SimilarityConfig(null, null, null);
    }
}
