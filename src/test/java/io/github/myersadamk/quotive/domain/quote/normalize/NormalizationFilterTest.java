package io.github.myersadamk.quotive.domain.quote.normalize;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.myersadamk.quotive.domain.quote.normalize.NormalizationFilter.FilterResult;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("NormalizationFilter")
class NormalizationFilterTest {

    @Nested
    @DisplayName("FilterResult sealed interface")
    class FilterResultTest {

        @Nested
        @DisplayName("Accept")
        class AcceptTest {

            @Test
            @DisplayName("should be terminal")
            void shouldBeTerminal() {
                var correction = new Normalization("corrected text", List.of("fixed em dash"), null, "TestFilter");
                var result = new FilterResult.Accept(correction);

                assertThat(result.isTerminal()).isTrue();
            }

            @Test
            @DisplayName("should contain correction")
            void shouldContainCorrection() {
                var correction = new Normalization(
                        "corrected text", List.of("fixed em dash"), new BigDecimal("0.95"), "TestFilter");
                var result = new FilterResult.Accept(correction);

                assertThat(result.normalization()).isEqualTo(correction);
            }
        }

        @Nested
        @DisplayName("Defer")
        class DeferTest {

            @Test
            @DisplayName("should not be terminal")
            void shouldNotBeTerminal() {
                var result = new FilterResult.Defer();

                assertThat(result.isTerminal()).isFalse();
            }
        }

        @Nested
        @DisplayName("Reject")
        class RejectTest {

            @Test
            @DisplayName("should be terminal")
            void shouldBeTerminal() {
                var result = new FilterResult.Reject("quote too malformed");

                assertThat(result.isTerminal()).isTrue();
            }

            @Test
            @DisplayName("should contain reason")
            void shouldContainReason() {
                var result = new FilterResult.Reject("quote too malformed");

                assertThat(result.reason()).isEqualTo("quote too malformed");
            }
        }
    }

    @Nested
    @DisplayName("Correction record")
    class NormalizationTest {

        @Test
        @DisplayName("should store all fields")
        void shouldStoreAllFields() {
            var correction = new Normalization(
                    "Hello — world",
                    List.of("replaced hyphen with em dash"),
                    new BigDecimal("0.95"),
                    "EmDashCorrectionFilter");

            assertThat(correction.normalizedText()).isEqualTo("Hello — world");
            assertThat(correction.changes()).containsExactly("replaced hyphen with em dash");
            assertThat(correction.confidence()).isEqualTo(new BigDecimal("0.95"));
            assertThat(correction.filterName()).isEqualTo("EmDashCorrectionFilter");
        }

        @Test
        @DisplayName("should allow null confidence for rule-based normalizations")
        void shouldAllowNullConfidence() {
            var correction = new Normalization(
                    "Hello — world", List.of("replaced hyphen with em dash"), null, "EmDashCorrectionFilter");

            assertThat(correction.confidence()).isNull();
        }
    }
}
