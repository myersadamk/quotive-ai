package io.github.myersadamk.quotive.domain.quote.normalize.correct;

import io.github.myersadamk.quotive.domain.quote.normalize.Normalization;
import io.github.myersadamk.quotive.domain.quote.normalize.NormalizationContext;
import io.github.myersadamk.quotive.domain.quote.normalize.NormalizationFilter;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Corrects malformed ellipses.
 *
 * <p>Replaces patterns like ",,," or ",..." with proper ellipsis "... ".
 */
@Component
@Order(2)
public class EllipsisCorrectionFilter implements NormalizationFilter {

    private static final String ELLIPSIS = "... ";

    // Pattern for multiple commas or comma-dots that should be ellipses
    private static final Pattern MALFORMED_ELLIPSIS = Pattern.compile(",{2,}|,\\.+");

    @Override
    public FilterResult evaluate(NormalizationContext context) {
        var text = context.currentText();
        var matcher = MALFORMED_ELLIPSIS.matcher(text);

        if (!matcher.find()) {
            return new FilterResult.Defer();
        }

        var corrected = MALFORMED_ELLIPSIS.matcher(text).replaceAll(ELLIPSIS).trim();

        var correction = Normalization.builder()
                .normalizedText(corrected)
                .changes(List.of("Replaced malformed ellipsis"))
                .confidence(null)
                .filterName(getClass().getSimpleName())
                .build();

        return new FilterResult.Accept(correction);
    }
}
