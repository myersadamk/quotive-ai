package io.github.myersadamk.quotive.domain.quote.normalize;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.myersadamk.quotive.domain.quote.model.Quote;
import io.github.myersadamk.quotive.domain.quote.normalize.NormalizationFilter.FilterResult;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("NormalizationPipeline")
class NormalizationPipelineTest {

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

    Normalization correction(String text, String change) {
        return Normalization.builder()
                .normalizedText(text)
                .changes(List.of(change))
                .confidence(null)
                .filterName("TestFilter")
                .build();
    }

    @Nested
    @DisplayName("when filters accept normalizations")
    class WhenFiltersAccept {

        @Test
        @DisplayName("should accumulate normalizations from multiple filters")
        void shouldAccumulatenormalizations() {
            NormalizationFilter filter1 = ctx -> new FilterResult.Accept(correction("step1", "change1"));
            NormalizationFilter filter2 = ctx -> new FilterResult.Accept(correction("step2", "change2"));

            var pipeline = new NormalizationPipeline(List.of(filter1, filter2));
            var result = pipeline.process(contextWithText("original"));

            assertThat(result.normalizations()).hasSize(2);
            assertThat(result.rejected()).isFalse();
        }

        @Test
        @DisplayName("should pass updated text to subsequent filters")
        void shouldPassUpdatedText() {
            NormalizationFilter filter1 = ctx -> {
                assertThat(ctx.currentText()).isEqualTo("original");
                return new FilterResult.Accept(correction("modified", "change1"));
            };
            NormalizationFilter filter2 = ctx -> {
                assertThat(ctx.currentText()).isEqualTo("modified");
                return new FilterResult.Defer();
            };

            var pipeline = new NormalizationPipeline(List.of(filter1, filter2));
            pipeline.process(contextWithText("original"));
        }
    }

    @Nested
    @DisplayName("when filters defer")
    class WhenFiltersDefer {

        @Test
        @DisplayName("should continue to next filter")
        void shouldContinueToNextFilter() {
            NormalizationFilter deferFilter = ctx -> new FilterResult.Defer();
            NormalizationFilter acceptFilter = ctx -> new FilterResult.Accept(correction("fixed", "change"));

            var pipeline = new NormalizationPipeline(List.of(deferFilter, acceptFilter));
            var result = pipeline.process(contextWithText("original"));

            assertThat(result.normalizations()).hasSize(1);
        }

        @Test
        @DisplayName("should return empty result when all defer")
        void shouldReturnEmptyWhenAllDefer() {
            NormalizationFilter filter1 = ctx -> new FilterResult.Defer();
            NormalizationFilter filter2 = ctx -> new FilterResult.Defer();

            var pipeline = new NormalizationPipeline(List.of(filter1, filter2));
            var result = pipeline.process(contextWithText("original"));

            assertThat(result.normalizations()).isEmpty();
            assertThat(result.rejected()).isFalse();
        }
    }

    @Nested
    @DisplayName("when filter rejects")
    class WhenFilterRejects {

        @Test
        @DisplayName("should stop pipeline and mark as rejected")
        void shouldStopPipeline() {
            NormalizationFilter rejectFilter = ctx -> new FilterResult.Reject("too malformed");
            NormalizationFilter neverCalled = ctx -> {
                throw new AssertionError("Should not be called after reject");
            };

            var pipeline = new NormalizationPipeline(List.of(rejectFilter, neverCalled));
            var result = pipeline.process(contextWithText("original"));

            assertThat(result.rejected()).isTrue();
            assertThat(result.rejectReason()).isEqualTo("too malformed");
        }

        @Test
        @DisplayName("should preserve normalizations made before rejection")
        void shouldPreservenormalizationsBeforeReject() {
            NormalizationFilter acceptFilter = ctx -> new FilterResult.Accept(correction("fixed", "change"));
            NormalizationFilter rejectFilter = ctx -> new FilterResult.Reject("too malformed");

            var pipeline = new NormalizationPipeline(List.of(acceptFilter, rejectFilter));
            var result = pipeline.process(contextWithText("original"));

            assertThat(result.rejected()).isTrue();
            assertThat(result.normalizations()).hasSize(1);
        }
    }

    @Nested
    @DisplayName("result methods")
    class ResultMethods {

        @Test
        @DisplayName("should provide final text after all normalizations")
        void shouldProvideFinalText() {
            NormalizationFilter filter1 = ctx -> new FilterResult.Accept(correction("step1", "change1"));
            NormalizationFilter filter2 = ctx -> new FilterResult.Accept(correction("final", "change2"));

            var pipeline = new NormalizationPipeline(List.of(filter1, filter2));
            var result = pipeline.process(contextWithText("original"));

            assertThat(result.finalText()).isEqualTo("final");
        }

        @Test
        @DisplayName("should return original text when no normalizations")
        void shouldReturnOriginalWhenNonormalizations() {
            NormalizationFilter deferFilter = ctx -> new FilterResult.Defer();

            var pipeline = new NormalizationPipeline(List.of(deferFilter));
            var result = pipeline.process(contextWithText("original"));

            assertThat(result.finalText()).isEqualTo("original");
        }
    }
}
