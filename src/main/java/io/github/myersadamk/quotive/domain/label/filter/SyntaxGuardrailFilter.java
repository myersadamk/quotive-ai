package io.github.myersadamk.quotive.domain.label.filter;

import java.util.regex.Pattern;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Validates syntax of suggested values.
 *
 * <p>Substitutes malformed values with "unknown" before more expensive checks (e.g., embeddings).
 * Values that pass syntax check defer to the next filter.
 */
@Component
@Order(2)
public class SyntaxGuardrailFilter implements LabelResponseFilter {

    private static final int MIN_LENGTH = 2;
    private static final int MAX_LENGTH = 50;
    private static final Pattern VALID_PATTERN = Pattern.compile("^[a-z][a-z0-9]*$");

    private static final String UNKNOWN = "unknown";

    @Override
    public FilterResult filter(String rawValue, FilterContext ctx) {
        if (rawValue == null || rawValue.isBlank()) {
            return new FilterResult.Substitute(rawValue, UNKNOWN);
        }

        if (rawValue.length() < MIN_LENGTH) {
            return new FilterResult.Substitute(rawValue, UNKNOWN);
        }

        if (rawValue.length() > MAX_LENGTH) {
            return new FilterResult.Substitute(rawValue, UNKNOWN);
        }

        if (!VALID_PATTERN.matcher(rawValue).matches()) {
            return new FilterResult.Substitute(rawValue, UNKNOWN);
        }

        // Syntax is valid, defer to next filter
        return new FilterResult.Defer("passed syntax check");
    }
}
