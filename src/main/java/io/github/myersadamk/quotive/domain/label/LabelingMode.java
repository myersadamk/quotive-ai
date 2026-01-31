package io.github.myersadamk.quotive.domain.label;

/**
 * Mode for selecting which quotes to label.
 */
public enum LabelingMode {

    /**
     * Only label quotes that are missing labels for the specified pillars.
     */
    MISSING_ONLY,

    /**
     * Label all quotes up to the limit, regardless of existing labels.
     * Useful for relabeling with updated taxonomy or model.
     */
    ALL
}
