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

@DisplayName("EllipsisCorrectionFilter")
class EllipsisCorrectionFilterTest {

    EllipsisCorrectionFilter filter;

    @BeforeEach
    void setUp() {
        filter = new EllipsisCorrectionFilter();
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
    @DisplayName("when text contains malformed ellipses")
    class WhenMalformedEllipses {

        @Test
        @DisplayName("should replace multiple commas with ellipsis")
        void shouldReplaceMultipleCommas() {
            var ctx = contextWithText("So,,,,,she said");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().normalizedText()).isEqualTo("So... she said");
        }

        @Test
        @DisplayName("should replace comma-dots pattern")
        void shouldReplaceCommaDots() {
            var ctx = contextWithText("Wait,...what?");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().normalizedText()).isEqualTo("Wait... what?");
        }

        @Test
        @DisplayName("should handle multiple occurrences")
        void shouldHandleMultipleOccurrences() {
            var ctx = contextWithText("One,,,two,,,three");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().normalizedText()).isEqualTo("One... two... three");
        }

        @Test
        @DisplayName("should have null confidence for rule-based correction")
        void shouldHaveNullConfidence() {
            var ctx = contextWithText("So,,,she said");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().confidence()).isNull();
        }

        @Test
        @DisplayName("should include filter name")
        void shouldIncludeFilterName() {
            var ctx = contextWithText("So,,,she said");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().filterName()).isEqualTo("EllipsisCorrectionFilter");
        }
    }

    @Nested
    @DisplayName("when text has proper ellipses")
    class WhenProperEllipses {

        @Test
        @DisplayName("should defer when ellipsis is already correct")
        void shouldDeferWhenCorrect() {
            var ctx = contextWithText("Wait... what happened?");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Defer.class);
        }
    }

    @Nested
    @DisplayName("when text has no ellipsis patterns")
    class WhenNoEllipsisPatterns {

        @Test
        @DisplayName("should defer to next filter")
        void shouldDefer() {
            var ctx = contextWithText("A normal quote with no issues.");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Defer.class);
        }

        @Test
        @DisplayName("should not affect single commas")
        void shouldNotAffectSingleCommas() {
            var ctx = contextWithText("Hello, world.");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Defer.class);
        }
    }
}
