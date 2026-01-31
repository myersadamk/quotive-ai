package io.github.myersadamk.quotive.domain.quote.normalize.correct;

import io.github.myersadamk.quotive.domain.quote.normalize.Normalization;
import io.github.myersadamk.quotive.domain.quote.normalize.NormalizationContext;
import io.github.myersadamk.quotive.domain.quote.normalize.NormalizationFilter;
import java.util.List;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Converts straight quotes to curly (typographic) quotes.
 *
 * <p>Handles both double quotes ("...") and single quotes/apostrophes ('...).
 */
@Component
@Order(3)
public class CurlyQuoteCorrectionFilter implements NormalizationFilter {

    // Curly quote characters
    private static final char LEFT_DOUBLE_QUOTE = '“'; // "
    private static final char RIGHT_DOUBLE_QUOTE = '”'; // "
    private static final char LEFT_SINGLE_QUOTE = '‘'; // '
    private static final char RIGHT_SINGLE_QUOTE = '’'; // ' (also apostrophe)

    @Override
    public FilterResult evaluate(NormalizationContext context) {
        var text = context.currentText();

        // Check if there are any straight quotes to convert
        if (!containsStraightQuotes(text)) {
            return new FilterResult.Defer();
        }

        var corrected = convertQuotes(text);

        var correction = Normalization.builder()
                .normalizedText(corrected)
                .changes(List.of("Converted straight quotes to curly quotes"))
                .confidence(null)
                .filterName(getClass().getSimpleName())
                .build();

        return new FilterResult.Accept(correction);
    }

    private boolean containsStraightQuotes(String text) {
        return text.contains("\"") || text.contains("'");
    }

    private String convertQuotes(String text) {
        var result = new StringBuilder();
        var inDoubleQuote = false;

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);

            if (c == '"') {
                if (inDoubleQuote) {
                    result.append(RIGHT_DOUBLE_QUOTE);
                } else {
                    result.append(LEFT_DOUBLE_QUOTE);
                }
                inDoubleQuote = !inDoubleQuote;
            } else if (c == '\'') {
                // Determine if this is an apostrophe or quote based on context
                if (isApostrophe(text, i)) {
                    result.append(RIGHT_SINGLE_QUOTE); // apostrophe
                } else if (isOpeningSingleQuote(text, i)) {
                    result.append(LEFT_SINGLE_QUOTE);
                } else {
                    result.append(RIGHT_SINGLE_QUOTE);
                }
            } else {
                result.append(c);
            }
        }

        return result.toString();
    }

    private boolean isApostrophe(String text, int pos) {
        // Apostrophe is typically between letters (e.g., it's, don't)
        if (pos > 0 && pos < text.length() - 1) {
            char before = text.charAt(pos - 1);
            char after = text.charAt(pos + 1);
            return Character.isLetter(before) && Character.isLetter(after);
        }
        return false;
    }

    private boolean isOpeningSingleQuote(String text, int pos) {
        // Opening quote typically follows a space or is at the start
        if (pos == 0) {
            return true;
        }
        char before = text.charAt(pos - 1);
        return Character.isWhitespace(before) || before == '(' || before == '[';
    }
}
