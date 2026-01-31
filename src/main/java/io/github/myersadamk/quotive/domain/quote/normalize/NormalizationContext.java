package io.github.myersadamk.quotive.domain.quote.normalize;

import io.github.myersadamk.quotive.domain.quote.model.Quote;
import java.util.List;
import java.util.UUID;
import lombok.Builder;

/**
 * Context passed through the correction filter chain.
 *
 * @param quoteId the quote's unique identifier
 * @param quote the quote being evaluated
 * @param currentText the current text (may have upstream normalizations applied)
 * @param accumulated normalizations from earlier filters in the chain
 * @param flaggedForLlm whether this quote has been flagged for LLM review
 */
@Builder
public record NormalizationContext(
        UUID quoteId, Quote quote, String currentText, List<Normalization> accumulated, boolean flaggedForLlm) {

    public NormalizationContext {
        if (accumulated == null) accumulated = List.of();
    }

    /**
     * Create a new context with an additional correction accumulated.
     */
    public NormalizationContext withCorrection(Normalization normalization) {
        var newAccumulated = new java.util.ArrayList<>(accumulated);
        newAccumulated.add(normalization);
        return new NormalizationContext(
                quoteId, quote, normalization.normalizedText(), List.copyOf(newAccumulated), flaggedForLlm);
    }

    /**
     * Create a new context with the flaggedForLlm flag set.
     */
    public NormalizationContext withFlaggedForLlm() {
        return new NormalizationContext(quoteId, quote, currentText, accumulated, true);
    }
}
