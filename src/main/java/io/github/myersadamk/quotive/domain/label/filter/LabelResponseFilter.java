package io.github.myersadamk.quotive.domain.label.filter;

/**
 * Post-processes raw LLM output for a single pillar.
 *
 * <p>Filters are composed into a chain. On {@link FilterResult.Accept} or
 * {@link FilterResult.Substitute}, the chain short-circuits. On {@link FilterResult.Reject},
 * processing continues to the next filter.
 */
public interface LabelResponseFilter {

    /**
     * Process a label response, potentially transforming or rejecting it.
     *
     * @param rawValue the raw value from the LLM (trimmed, lowercased)
     * @param ctx context including pillar config and taxonomy
     * @return result indicating accept, substitute, or reject
     */
    FilterResult filter(String rawValue, FilterContext ctx);

    /**
     * Result of filtering a label response.
     */
    sealed interface FilterResult
            permits FilterResult.Accept, FilterResult.Substitute, FilterResult.Defer, FilterResult.Reject {

        /**
         * Whether this result terminates the filter chain.
         * Terminal results (Accept, Substitute, Reject) stop processing.
         * Non-terminal results (Defer) continue to the next filter.
         */
        default boolean isTerminal() {
            return true; // Most results are terminal
        }

        /**
         * Accept the value (original or normalized). Chain stops.
         */
        record Accept(String value) implements FilterResult {}

        /**
         * Substitute with a different canonical value. Chain stops.
         */
        record Substitute(String original, String canonical) implements FilterResult {}

        /**
         * Defer to next filter - this filter cannot/will not handle the value.
         * Chain continues to next filter.
         */
        record Defer(String reason) implements FilterResult {
            @Override
            public boolean isTerminal() {
                return false;
            }
        }

        /**
         * Reject the value definitively - the value is invalid and should not be accepted.
         * Chain stops with this rejection.
         */
        record Reject(String reason) implements FilterResult {}
    }
}
