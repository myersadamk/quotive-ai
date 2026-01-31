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

@DisplayName("SentenceCaseFilter")
class SentenceCaseFilterTest {

    SentenceCaseFilter filter;

    @BeforeEach
    void setUp() {
        filter = new SentenceCaseFilter();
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
    @DisplayName("when lowercase after period")
    class WhenLowercaseAfterPeriod {

        @Test
        @DisplayName("should capitalize")
        void shouldCapitalize() {
            var ctx = contextWithText("First sentence. second sentence.");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().normalizedText()).isEqualTo("First sentence. Second sentence.");
        }
    }

    @Nested
    @DisplayName("when lowercase after exclamation")
    class WhenLowercaseAfterExclamation {

        @Test
        @DisplayName("should capitalize")
        void shouldCapitalize() {
            var ctx = contextWithText("Wow! that is amazing!");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().normalizedText()).isEqualTo("Wow! That is amazing!");
        }
    }

    @Nested
    @DisplayName("when lowercase after question mark")
    class WhenLowercaseAfterQuestion {

        @Test
        @DisplayName("should capitalize")
        void shouldCapitalize() {
            var ctx = contextWithText("Why? because it matters.");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().normalizedText()).isEqualTo("Why? Because it matters.");
        }
    }

    @Nested
    @DisplayName("when multiple issues")
    class WhenMultipleIssues {

        @Test
        @DisplayName("should fix all")
        void shouldFixAll() {
            var ctx = contextWithText("One. two. three!");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().normalizedText()).isEqualTo("One. Two. Three!");
        }
    }

    @Nested
    @DisplayName("when already correct")
    class WhenAlreadyCorrect {

        @Test
        @DisplayName("should defer")
        void shouldDefer() {
            var ctx = contextWithText("First sentence. Second sentence.");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Defer.class);
        }
    }

    @Nested
    @DisplayName("when no sentence-ending punctuation")
    class WhenNoSentenceEnding {

        @Test
        @DisplayName("should defer")
        void shouldDefer() {
            var ctx = contextWithText("Just a single statement");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Defer.class);
        }
    }

    @Nested
    @DisplayName("edge cases")
    class EdgeCases {

        @Test
        @DisplayName("should handle abbreviations like Mr.")
        void shouldHandleAbbreviations() {
            // Mr. smith should become Mr. Smith
            var ctx = contextWithText("Hello Mr. smith.");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().normalizedText()).isEqualTo("Hello Mr. Smith.");
        }
    }

    @Nested
    @DisplayName("filter metadata")
    class FilterMetadata {

        @Test
        @DisplayName("should have null confidence")
        void shouldHaveNullConfidence() {
            var ctx = contextWithText("One. two.");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().confidence()).isNull();
        }

        @Test
        @DisplayName("should include filter name")
        void shouldIncludeFilterName() {
            var ctx = contextWithText("One. two.");

            var result = filter.evaluate(ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            var accept = (FilterResult.Accept) result;
            assertThat(accept.normalization().filterName()).isEqualTo("SentenceCaseFilter");
        }
    }
}
