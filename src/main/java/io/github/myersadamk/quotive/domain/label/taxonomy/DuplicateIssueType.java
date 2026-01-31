package io.github.myersadamk.quotive.domain.label.taxonomy;

/**
 * Classification of why two labels are considered duplicates.
 *
 * <p>Used to guide merge decisions and enable filtering by issue type
 * for bulk operations (e.g., auto-merge all TYPO issues).
 */
public enum DuplicateIssueType {
    /**
     * Spelling error (e.g., "Irrverent" / "Irreverent").
     * Safe for automatic merging.
     */
    TYPO("Spelling error", true),

    /**
     * Singular vs plural form (e.g., "Artist" / "Artists").
     * Usually safe for automatic merging to singular.
     */
    SINGULAR_PLURAL("Singular/plural variation", true),

    /**
     * Derived form (e.g., "Irony" / "Ironic", "Inspire" / "Inspiring").
     * May require review depending on semantic distinction.
     */
    DERIVATIONAL("Word derivation", false),

    /**
     * Regional spelling variation (e.g., "Theater" / "Theatre").
     * Pick one standard for consistency.
     */
    REGIONAL_SPELLING("Regional spelling variation", true),

    /**
     * Semantically similar but distinct words (e.g., "Revenge" / "Vengeance").
     * Requires human judgment - may or may not be true duplicates.
     */
    SEMANTIC("Semantic similarity", false),

    /**
     * Abbreviation vs full form (e.g., "Technology" / "Tech").
     * Usually keep full form.
     */
    ABBREVIATION("Abbreviation", true),

    /**
     * Informal vs formal form (e.g., "British" / "Brits").
     * Usually keep formal form.
     */
    INFORMAL("Informal variation", true);

    private final String description;
    private final boolean autoMergeSafe;

    DuplicateIssueType(String description, boolean autoMergeSafe) {
        this.description = description;
        this.autoMergeSafe = autoMergeSafe;
    }

    /**
     * Human-readable description of this issue type.
     */
    public String description() {
        return description;
    }

    /**
     * Whether this issue type is generally safe for automatic merging
     * without human review.
     */
    public boolean isAutoMergeSafe() {
        return autoMergeSafe;
    }
}
