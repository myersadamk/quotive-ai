package io.github.myersadamk.quotive.domain.quote.normalize;

/**
 * Evaluates a quote for potential typographical normalizations.
 *
 * <p>Filters are composed into a pipeline. On {@link FilterResult.Accept},
 * the correction is accumulated. On {@link FilterResult.Reject}, the quote
 * is excluded from normalization. On {@link FilterResult.Defer}, processing
 * continues to the next filter.
 */
public interface NormalizationFilter {

    /**
     * Evaluate a quote for normalizations.
     *
     * @param context the quote context including current text and accumulated normalizations
     * @return result indicating accept (with correction), defer, or reject
     */
    FilterResult evaluate(NormalizationContext context);

    /**
     * Result of evaluating a quote for normalizations.
     */
    sealed interface FilterResult permits FilterResult.Accept, FilterResult.Defer, FilterResult.Reject {

        /**
         * Whether this result terminates the filter chain.
         * Terminal results (Accept with correction, Reject) stop processing.
         * Non-terminal results (Defer) continue to the next filter.
         */
        default boolean isTerminal() {
            return true;
        }

        /**
         * Accept with a correction. Chain continues to accumulate more normalizations.
         */
        record Accept(Normalization normalization) implements FilterResult {}

        /**
         * Defer to next filter - this filter found no normalizations needed.
         * Chain continues to next filter.
         */
        record Defer() implements FilterResult {
            @Override
            public boolean isTerminal() {
                return false;
            }
        }

        /**
         * Reject the quote definitively - too malformed or should be excluded.
         * Chain stops with this rejection.
         */
        record Reject(String reason) implements FilterResult {}
    }
}
