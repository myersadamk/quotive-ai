package io.github.myersadamk.quotive.domain.quote.normalize.correct;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.myersadamk.quotive.domain.quote.model.Quote;
import io.github.myersadamk.quotive.domain.quote.normalize.NormalizationContext;
import io.github.myersadamk.quotive.domain.quote.normalize.NormalizationFilter.FilterResult;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("CurlyQuoteCorrectionFilter")
class CurlyQuoteCorrectionFilterTest {

    // Curly quote characters for assertions
    private static final String LEFT_DOUBLE = "\u201C";
    private static final String RIGHT_DOUBLE = "\u201D";
    private static final String LEFT_SINGLE = "\u2018";
    private static final String RIGHT_SINGLE = "\u2019";

    CurlyQuoteCorrectionFilter filter;

    @BeforeEach
    void setUp() {
        filter = new CurlyQuoteCorrectionFilter();
    }

    NormalizationContext contextWithText(String text) {
        var quote = Quote.builder().text(text).authorName("Test Author").build();
        return NormalizationContext.builder()
                .quoteId(UUID.randomUUID())
                .quote(quote)
                .currentText(text)
                .accumulated(List.of())
                .flaggedForLlm(false)
                .build();
    }

    @Nested
    @DisplayName("when text contains straight double quotes")
    class WhenStraightDoubleQuotes {

        @Test
        @DisplayName("should convert to curly quotes")
        void shouldConvertToCurlyQuotes() {
            var ctx = contextWithText("He said \"Hello\" to her.");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().normalizedText())
                    .isEqualTo("He said " + LEFT_DOUBLE + "Hello" + RIGHT_DOUBLE + " to her.");
        }

        @Test
        @DisplayName("should handle multiple quote pairs")
        void shouldHandleMultiplePairs() {
            var ctx = contextWithText("\"One\" and \"Two\"");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().normalizedText())
                    .isEqualTo(LEFT_DOUBLE + "One" + RIGHT_DOUBLE + " and " + LEFT_DOUBLE + "Two" + RIGHT_DOUBLE);
        }
    }

    @Nested
    @DisplayName("when text contains straight single quotes")
    class WhenStraightSingleQuotes {

        @Test
        @DisplayName("should convert apostrophes to curly")
        void shouldConvertApostrophes() {
            var ctx = contextWithText("It's a beautiful day.");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().normalizedText()).isEqualTo("It" + RIGHT_SINGLE + "s a beautiful day.");
        }

        @Test
        @DisplayName("should convert single quotes around words")
        void shouldConvertSingleQuotesAroundWords() {
            var ctx = contextWithText("She said 'hello' quietly.");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().normalizedText())
                    .isEqualTo("She said " + LEFT_SINGLE + "hello" + RIGHT_SINGLE + " quietly.");
        }
    }

    @Nested
    @DisplayName("when text already has curly quotes")
    class WhenAlreadyCurlyQuotes {

        @Test
        @DisplayName("should defer since no correction needed")
        void shouldDefer() {
            var ctx = contextWithText("He said " + LEFT_DOUBLE + "Hello" + RIGHT_DOUBLE + " to her.");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Defer.class);
        }
    }

    @Nested
    @DisplayName("when text has no quotes")
    class WhenNoQuotes {

        @Test
        @DisplayName("should defer to next filter")
        void shouldDefer() {
            var ctx = contextWithText("A simple statement.");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Defer.class);
        }
    }

    @Nested
    @DisplayName("filter metadata")
    class FilterMetadata {

        @Test
        @DisplayName("should have null confidence")
        void shouldHaveNullConfidence() {
            var ctx = contextWithText("He said \"hi\"");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().confidence()).isNull();
        }

        @Test
        @DisplayName("should include filter name")
        void shouldIncludeFilterName() {
            var ctx = contextWithText("He said \"hi\"");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().filterName()).isEqualTo("CurlyQuoteCorrectionFilter");
        }
    }
}
