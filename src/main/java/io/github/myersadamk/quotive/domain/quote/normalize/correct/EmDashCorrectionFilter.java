package io.github.myersadamk.quotive.domain.quote.normalize.correct;

import io.github.myersadamk.quotive.domain.quote.normalize.Normalization;
import io.github.myersadamk.quotive.domain.quote.normalize.NormalizationContext;
import io.github.myersadamk.quotive.domain.quote.normalize.NormalizationFilter;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Corrects hyphens that should be em dashes.
 *
 * <p>Detects hyphens between words that are likely meant to be em dashes
 * (indicating a break in thought) rather than legitimate hyphenation
 * (compound words like "well-known" or prefixes like "self-aware").
 */
@Component
@Order(1)
public class EmDashCorrectionFilter implements NormalizationFilter {

    private static final String EM_DASH = " — ";

    // Common hyphenated prefixes that should NOT be converted to em dashes
    private static final Set<String> HYPHENATED_PREFIXES = Set.of(
            "self", "well", "half", "all", "ex", "anti", "co", "counter", "cross", "multi", "non", "over", "post",
            "pre", "pro", "re", "semi", "sub", "super", "trans", "ultra", "un", "under");

    @Override
    public FilterResult evaluate(NormalizationContext context) {
        var text = context.currentText();

        // Collect all hyphen positions that should be converted
        var hyphenPositions = new ArrayList<Integer>();

        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '-' && i > 0 && i < text.length() - 1) {
                // Check if hyphen is between word characters
                if (Character.isLetterOrDigit(text.charAt(i - 1)) && Character.isLetterOrDigit(text.charAt(i + 1))) {
                    // Find the word before the hyphen
                    var wordStart = i - 1;
                    while (wordStart > 0 && Character.isLetterOrDigit(text.charAt(wordStart - 1))) {
                        wordStart--;
                    }
                    var wordBefore = text.substring(wordStart, i).toLowerCase();

                    if (!isLegitimateHyphenation(wordBefore)) {
                        hyphenPositions.add(i);
                    }
                }
            }
        }

        if (hyphenPositions.isEmpty()) {
            return new FilterResult.Defer();
        }

        // Build result by replacing hyphens at collected positions
        var result = new StringBuilder();
        var lastEnd = 0;

        for (int hyphenPos : hyphenPositions) {
            result.append(text, lastEnd, hyphenPos);
            result.append(EM_DASH);
            lastEnd = hyphenPos + 1; // Skip the hyphen
        }
        result.append(text.substring(lastEnd));

        var correction = Normalization.builder()
                .normalizedText(result.toString())
                .changes(List.of("Replaced hyphen with em dash"))
                .confidence(null)
                .filterName(getClass().getSimpleName())
                .build();

        return new FilterResult.Accept(correction);
    }

    private boolean isLegitimateHyphenation(String before) {
        // Common hyphenated prefixes like "self-aware", "well-known"
        return HYPHENATED_PREFIXES.contains(before);
    }
}
