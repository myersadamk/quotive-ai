package io.github.myersadamk.quotive.domain.quote.normalize.correct;

import io.github.myersadamk.quotive.domain.quote.normalize.Normalization;
import io.github.myersadamk.quotive.domain.quote.normalize.NormalizationContext;
import io.github.myersadamk.quotive.domain.quote.normalize.NormalizationFilter;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Capitalizes letters after sentence-ending punctuation.
 *
 * <p>Fixes patterns like "First. second" to "First. Second".
 */
@Component
@Order(6)
public class SentenceCaseFilter implements NormalizationFilter {

    // Pattern: sentence-ending punctuation, optional space(s), then lowercase letter
    private static final Pattern SENTENCE_START = Pattern.compile("([.!?])\\s+([a-z])");

    @Override
    public FilterResult evaluate(NormalizationContext context) {
        var text = context.currentText();
        var matcher = SENTENCE_START.matcher(text);

        if (!matcher.find()) {
            return new FilterResult.Defer();
        }

        // Reset and replace
        var corrected = SENTENCE_START.matcher(text).replaceAll(match -> {
            var punctuation = match.group(1);
            var letter = match.group(2).toUpperCase();
            return punctuation + " " + letter;
        });

        if (corrected.equals(text)) {
            return new FilterResult.Defer();
        }

        var correction = Normalization.builder()
                .normalizedText(corrected)
                .changes(List.of("Capitalized sentence start"))
                .confidence(null)
                .filterName(getClass().getSimpleName())
                .build();

        return new FilterResult.Accept(correction);
    }
}
