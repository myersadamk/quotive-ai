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

@DisplayName("EmDashCorrectionFilter")
class EmDashCorrectionFilterTest {

    EmDashCorrectionFilter filter;

    @BeforeEach
    void setUp() {
        filter = new EmDashCorrectionFilter();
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
    @DisplayName("when text contains hyphen between words")
    class WhenHyphenBetweenWords {

        @Test
        @DisplayName("should replace with em dash and spaces")
        void shouldReplaceWithEmDash() {
            var ctx = contextWithText("So it goes-and it will be.");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().normalizedText()).isEqualTo("So it goes — and it will be.");
        }

        @Test
        @DisplayName("should record the change description")
        void shouldRecordChangeDescription() {
            var ctx = contextWithText("Life-what a mystery.");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().changes()).contains("Replaced hyphen with em dash");
        }

        @Test
        @DisplayName("should have null confidence for rule-based correction")
        void shouldHaveNullConfidence() {
            var ctx = contextWithText("Hello-world");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().confidence()).isNull();
        }

        @Test
        @DisplayName("should include filter name")
        void shouldIncludeFilterName() {
            var ctx = contextWithText("Hello-world");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().filterName()).isEqualTo("EmDashCorrectionFilter");
        }

        @Test
        @DisplayName("should handle multiple hyphens in text")
        void shouldHandleMultipleHyphens() {
            var ctx = contextWithText("One-two-three");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().normalizedText()).isEqualTo("One — two — three");
        }
    }

    @Nested
    @DisplayName("when text contains legitimate hyphens")
    class WhenLegitimateHyphens {

        @Test
        @DisplayName("should preserve hyphenated compounds like well-known")
        void shouldPreserveHyphenatedCompounds() {
            var ctx = contextWithText("A well-known fact.");

            var result = filter.evaluate(ctx);

            // This is a legitimate hyphenated compound, but our simple pattern
            // can't distinguish. For now, we defer and let LLM handle it.
            // Or we can be conservative and still replace, then user reviews.
            // Design decision: be conservative - only replace obvious cases.
            assertThat(result).isInstanceOf(FilterResult.Defer.class);
        }

        @Test
        @DisplayName("should preserve hyphenated prefixes like self-aware")
        void shouldPreserveHyphenatedPrefixes() {
            var ctx = contextWithText("She was self-aware.");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Defer.class);
        }
    }

    @Nested
    @DisplayName("when text has no hyphens")
    class WhenNoHyphens {

        @Test
        @DisplayName("should defer to next filter")
        void shouldDefer() {
            var ctx = contextWithText("A simple quote with no issues.");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Defer.class);
        }
    }

    @Nested
    @DisplayName("when text already has em dashes")
    class WhenAlreadyHasEmDashes {

        @Test
        @DisplayName("should defer since no correction needed")
        void shouldDefer() {
            var ctx = contextWithText("Already correct — like this.");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Defer.class);
        }
    }
}
