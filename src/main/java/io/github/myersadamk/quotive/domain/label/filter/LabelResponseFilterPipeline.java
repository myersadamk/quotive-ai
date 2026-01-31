package io.github.myersadamk.quotive.domain.label.filter;

import io.github.myersadamk.quotive.domain.label.filter.LabelResponseFilter.FilterResult;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Runs a chain of filters on a label response.
 *
 * <p>Filters are executed in order. The chain short-circuits on:
 * <ul>
 *   <li>{@link FilterResult.Accept} - value accepted</li>
 *   <li>{@link FilterResult.Substitute} - value substituted with canonical</li>
 *   <li>{@link FilterResult.Reject} - value definitively rejected</li>
 * </ul>
 *
 * <p>On {@link FilterResult.Defer}, processing continues to the next filter.
 */
@Component
@RequiredArgsConstructor
public class LabelResponseFilterPipeline {

    private final List<LabelResponseFilter> filters;

    /**
     * Run the filter chain on a raw value.
     *
     * @param rawValue the value to filter
     * @param ctx filter context
     * @return the final filter result
     */
    public FilterResult run(String rawValue, FilterContext ctx) {
        FilterResult lastResult = new FilterResult.Reject("no filters configured");

        for (LabelResponseFilter filter : filters) {
            lastResult = filter.filter(rawValue, ctx);

            // Terminal results stop the chain
            if (lastResult.isTerminal()) {
                return lastResult;
            }
        }

        return lastResult;
    }
}
