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

@DisplayName("PunctuationSpacingFilter")
class PunctuationSpacingFilterTest {

    PunctuationSpacingFilter filter;

    @BeforeEach
    void setUp() {
        filter = new PunctuationSpacingFilter();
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
    @DisplayName("when semicolon lacks trailing space")
    class WhenSemicolonLacksSpace {

        @Test
        @DisplayName("should add space after semicolon")
        void shouldAddSpaceAfterSemicolon() {
            var ctx = contextWithText("naught;living");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().normalizedText()).isEqualTo("naught; living");
        }

        @Test
        @DisplayName("should handle multiple semicolons")
        void shouldHandleMultipleSemicolons() {
            var ctx = contextWithText("one;two;three");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().normalizedText()).isEqualTo("one; two; three");
        }
    }

    @Nested
    @DisplayName("when colon lacks trailing space")
    class WhenColonLacksSpace {

        @Test
        @DisplayName("should add space after colon")
        void shouldAddSpaceAfterColon() {
            var ctx = contextWithText("Remember:always");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().normalizedText()).isEqualTo("Remember: always");
        }
    }

    @Nested
    @DisplayName("when punctuation already has space")
    class WhenAlreadyHasSpace {

        @Test
        @DisplayName("should defer for semicolon")
        void shouldDeferForSemicolon() {
            var ctx = contextWithText("one; two");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Defer.class);
        }

        @Test
        @DisplayName("should defer for colon")
        void shouldDeferForColon() {
            var ctx = contextWithText("Remember: always");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Defer.class);
        }
    }

    @Nested
    @DisplayName("when no relevant punctuation")
    class WhenNoRelevantPunctuation {

        @Test
        @DisplayName("should defer")
        void shouldDefer() {
            var ctx = contextWithText("Normal text here.");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Defer.class);
        }
    }

    @Nested
    @DisplayName("edge cases")
    class EdgeCases {

        @Test
        @DisplayName("should not add space at end of text")
        void shouldNotAddSpaceAtEnd() {
            var ctx = contextWithText("The end:");

            var result = filter.evaluate(ctx);

            // Colon at end with nothing after - no space needed
            assertThat(result).isInstanceOf(FilterResult.Defer.class);
        }

        @Test
        @DisplayName("should not affect time formats")
        void shouldNotAffectTimeFormats() {
            var ctx = contextWithText("At 10:30 AM");

            var result = filter.evaluate(ctx);

            // Colon followed by digit is likely time format
            assertThat(result).isInstanceOf(FilterResult.Defer.class);
        }
    }

    @Nested
    @DisplayName("filter metadata")
    class FilterMetadata {

        @Test
        @DisplayName("should have null confidence")
        void shouldHaveNullConfidence() {
            var ctx = contextWithText("one;two");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().confidence()).isNull();
        }

        @Test
        @DisplayName("should include filter name")
        void shouldIncludeFilterName() {
            var ctx = contextWithText("one;two");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().filterName()).isEqualTo("PunctuationSpacingFilter");
        }
    }
}
