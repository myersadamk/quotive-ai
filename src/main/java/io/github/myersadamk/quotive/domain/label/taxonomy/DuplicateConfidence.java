package io.github.myersadamk.quotive.domain.label.taxonomy;

/**
 * Confidence levels for duplicate label detection.
 *
 * <p>Maps internal similarity thresholds to business terms, keeping
 * the API stable even if thresholds change.
 *
 * @see TaxonomyService for threshold mapping
 */
public enum DuplicateConfidence {
    /**
     * Very high confidence (>= 0.95 similarity).
     * Auto-merge candidates - almost certainly duplicates.
     */
    VERY_HIGH(0.95),

    /**
     * High confidence (>= 0.90 similarity).
     * Likely duplicates, safe for automated merging in most cases.
     */
    HIGH(0.90),

    /**
     * Medium confidence (>= 0.85 similarity).
     * Review recommended before merging.
     */
    MEDIUM(0.85),

    /**
     * Low confidence (>= 0.80 similarity).
     * Possible duplicates, requires careful human review.
     */
    LOW(0.80);

    private final double minimumThreshold;

    DuplicateConfidence(double minimumThreshold) {
        this.minimumThreshold = minimumThreshold;
    }

    /**
     * The minimum similarity threshold for this confidence level.
     */
    public double minimumThreshold() {
        return minimumThreshold;
    }

    /**
     * Determine confidence level from a similarity score.
     *
     * @param similarity cosine similarity [0, 1]
     * @return confidence level, or null if below LOW threshold
     */
    public static DuplicateConfidence fromSimilarity(double similarity) {
        if (similarity >= VERY_HIGH.minimumThreshold) return VERY_HIGH;
        if (similarity >= HIGH.minimumThreshold) return HIGH;
        if (similarity >= MEDIUM.minimumThreshold) return MEDIUM;
        if (similarity >= LOW.minimumThreshold) return LOW;
        return null;
    }
}
