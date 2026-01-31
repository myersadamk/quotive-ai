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

@DisplayName("WhitespaceCorrectionFilter")
class WhitespaceCorrectionFilterTest {

    WhitespaceCorrectionFilter filter;

    @BeforeEach
    void setUp() {
        filter = new WhitespaceCorrectionFilter();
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
    @DisplayName("when text has multiple spaces")
    class WhenMultipleSpaces {

        @Test
        @DisplayName("should collapse to single space")
        void shouldCollapseToSingleSpace() {
            var ctx = contextWithText("Too   many    spaces.");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().normalizedText()).isEqualTo("Too many spaces.");
        }
    }

    @Nested
    @DisplayName("when text has leading/trailing whitespace")
    class WhenLeadingTrailingWhitespace {

        @Test
        @DisplayName("should trim whitespace")
        void shouldTrimWhitespace() {
            var ctx = contextWithText("  Hello world.  ");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().normalizedText()).isEqualTo("Hello world.");
        }
    }

    @Nested
    @DisplayName("when text has both issues")
    class WhenBothIssues {

        @Test
        @DisplayName("should fix all whitespace issues")
        void shouldFixAllIssues() {
            var ctx = contextWithText("  Multiple   issues   here.  ");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().normalizedText()).isEqualTo("Multiple issues here.");
        }
    }

    @Nested
    @DisplayName("when text is already normalized")
    class WhenAlreadyNormalized {

        @Test
        @DisplayName("should defer")
        void shouldDefer() {
            var ctx = contextWithText("Normal text here.");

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
            var ctx = contextWithText("Too   many");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().confidence()).isNull();
        }

        @Test
        @DisplayName("should include filter name")
        void shouldIncludeFilterName() {
            var ctx = contextWithText("Too   many");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().filterName()).isEqualTo("WhitespaceCorrectionFilter");
        }
    }
}
