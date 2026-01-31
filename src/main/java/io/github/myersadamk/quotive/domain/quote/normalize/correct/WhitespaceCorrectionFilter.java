package io.github.myersadamk.quotive.domain.quote.normalize.correct;

import io.github.myersadamk.quotive.domain.quote.normalize.Normalization;
import io.github.myersadamk.quotive.domain.quote.normalize.NormalizationContext;
import io.github.myersadamk.quotive.domain.quote.normalize.NormalizationFilter;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Normalizes whitespace issues.
 *
 * <p>Collapses multiple spaces to single space and trims leading/trailing whitespace.
 */
@Component
@Order(4)
public class WhitespaceCorrectionFilter implements NormalizationFilter {

    private static final Pattern MULTIPLE_SPACES = Pattern.compile(" {2,}");

    @Override
    public FilterResult evaluate(NormalizationContext context) {
        var text = context.currentText();
        var trimmed = text.trim();
        var normalized = MULTIPLE_SPACES.matcher(trimmed).replaceAll(" ");

        if (normalized.equals(text)) {
            return new FilterResult.Defer();
        }

        var correction = Normalization.builder()
                .normalizedText(normalized)
                .changes(List.of("Normalized whitespace"))
                .confidence(null)
                .filterName(getClass().getSimpleName())
                .build();

        return new FilterResult.Accept(correction);
    }
}
