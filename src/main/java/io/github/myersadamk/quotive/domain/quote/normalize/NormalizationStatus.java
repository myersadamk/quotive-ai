package io.github.myersadamk.quotive.domain.quote.normalize;

/**
 * Status of a normalized quote in the normalization pipeline.
 */
public enum NormalizationStatus {
    /** Awaiting review (low confidence) */
    PENDING,
    /** Normalization applied to quote.text */
    APPLIED,
    /** Manually rejected, quote unchanged */
    REJECTED,
    /** Was applied, then reverted */
    REVERTED
}
