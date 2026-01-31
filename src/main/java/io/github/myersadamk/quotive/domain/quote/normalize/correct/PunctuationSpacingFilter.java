package io.github.myersadamk.quotive.domain.quote.normalize.correct;

import io.github.myersadamk.quotive.domain.quote.normalize.Normalization;
import io.github.myersadamk.quotive.domain.quote.normalize.NormalizationContext;
import io.github.myersadamk.quotive.domain.quote.normalize.NormalizationFilter;
import java.util.ArrayList;
import java.util.List;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Adds missing spaces after semicolons and colons.
 *
 * <p>Fixes patterns like "word;word" or "word:word" but preserves
 * time formats (10:30) and other legitimate uses.
 */
@Component
@Order(5)
public class PunctuationSpacingFilter implements NormalizationFilter {

    @Override
    public FilterResult evaluate(NormalizationContext context) {
        var text = context.currentText();
        var positions = new ArrayList<Integer>();

        for (int i = 0; i < text.length() - 1; i++) {
            char c = text.charAt(i);
            char next = text.charAt(i + 1);

            if ((c == ';' || c == ':') && Character.isLetter(next)) {
                positions.add(i);
            }
        }

        if (positions.isEmpty()) {
            return new FilterResult.Defer();
        }

        // Build corrected string by inserting spaces after punctuation
        var result = new StringBuilder();
        var lastEnd = 0;

        for (int pos : positions) {
            result.append(text, lastEnd, pos + 1); // Include the punctuation
            result.append(' '); // Add space
            lastEnd = pos + 1;
        }
        result.append(text.substring(lastEnd));

        var correction = Normalization.builder()
                .normalizedText(result.toString())
                .changes(List.of("Added space after punctuation"))
                .confidence(null)
                .filterName(getClass().getSimpleName())
                .build();

        return new FilterResult.Accept(correction);
    }
}
