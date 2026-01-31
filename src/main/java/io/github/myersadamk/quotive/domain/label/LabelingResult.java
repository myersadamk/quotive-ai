package io.github.myersadamk.quotive.domain.label;

import io.github.myersadamk.quotive.domain.quote.QuoteLabelingService;
import java.util.UUID;
import org.springframework.lang.Nullable;

/**
 * Result of labeling a single quote for a single pillar.
 *
 * <p>Contains either a successful label value or an error message.
 * The {@link QuoteLabelingService} aggregates multiple results and handles persistence.
 *
 * @param quoteId the quote that was labeled
 * @param pillar the pillar that was labeled
 * @param value the label value (null if failed)
 * @param isNewLabel true if this value is new to the taxonomy
 * @param rationale the raw LLM response explaining the label choice (null if failed)
 * @param error error message if labeling failed (null if successful)
 */
public record LabelingResult(
        UUID quoteId,
        String pillar,
        @Nullable String value,
        boolean isNewLabel,
        @Nullable String rationale,
        @Nullable String error) {

    /**
     * Check if labeling succeeded.
     *
     * @return true if labeling produced a value without error
     */
    public boolean isSuccess() {
        return error == null && value != null;
    }

    /**
     * Create a successful result.
     *
     * @param quoteId the quote that was labeled
     * @param pillar the pillar that was labeled
     * @param value the label value
     * @param isNewLabel true if this is a new taxonomy value
     * @param rationale the raw LLM response explaining the label choice
     * @return successful result
     */
    public static LabelingResult success(
            UUID quoteId, String pillar, String value, boolean isNewLabel, String rationale) {
        return new LabelingResult(quoteId, pillar, value, isNewLabel, rationale, null);
    }

    /**
     * Create a failure result.
     *
     * @param quoteId the quote that failed labeling
     * @param pillar the pillar that failed
     * @param error description of what went wrong
     * @return failure result
     */
    public static LabelingResult failure(UUID quoteId, String pillar, String error) {
        return new LabelingResult(quoteId, pillar, null, false, null, error);
    }
}
