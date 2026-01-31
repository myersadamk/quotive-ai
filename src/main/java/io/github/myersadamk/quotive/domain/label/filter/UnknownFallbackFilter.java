package io.github.myersadamk.quotive.domain.label.filter;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Terminal filter that substitutes any remaining value with "unknown".
 *
 * <p>This is the last filter in the chain. If we reach here, no prior
 * filter accepted the value, so we fall back to "unknown".
 */
@Component
@Order(100)
public class UnknownFallbackFilter implements LabelResponseFilter {

    private static final String UNKNOWN = "unknown";

    @Override
    public FilterResult filter(String rawValue, FilterContext ctx) {
        return new FilterResult.Substitute(rawValue, UNKNOWN);
    }
}
