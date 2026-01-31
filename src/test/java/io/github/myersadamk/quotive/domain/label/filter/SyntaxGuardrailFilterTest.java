package io.github.myersadamk.quotive.domain.label.filter;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.myersadamk.quotive.config.TaxonomyConfig;
import io.github.myersadamk.quotive.domain.label.filter.LabelResponseFilter.FilterResult;
import io.github.myersadamk.quotive.domain.label.taxonomy.RuntimeTaxonomy;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SyntaxGuardrailFilterTest {

    @Mock
    RuntimeTaxonomy runtimeTaxonomy;

    @Mock
    TaxonomyConfig.PillarConfig pillarConfig;

    SyntaxGuardrailFilter filter;
    FilterContext ctx;

    @BeforeEach
    void setUp() {
        filter = new SyntaxGuardrailFilter();
        ctx = new FilterContext(UUID.randomUUID(), "mood", pillarConfig, runtimeTaxonomy);
    }

    @Nested
    class WhenValueIsValid {

        @Test
        void shouldDeferToNextFilter() {
            // This filter only handles invalid syntax; valid values defer to next filter
            FilterResult result = filter.filter("tranquil", ctx);

            // Defer means "I can't handle this, try next filter"
            assertThat(result).isInstanceOf(FilterResult.Defer.class);
            assertThat(((FilterResult.Defer) result).reason()).contains("passed syntax");
        }
    }

    @Nested
    class WhenValueIsBlank {

        @Test
        void shouldSubstituteUnknownForNullValue() {
            FilterResult result = filter.filter(null, ctx);

            assertThat(result).isInstanceOf(FilterResult.Substitute.class);
            var substitute = (FilterResult.Substitute) result;
            assertThat(substitute.canonical()).isEqualTo("unknown");
        }

        @Test
        void shouldSubstituteUnknownForEmptyValue() {
            FilterResult result = filter.filter("", ctx);

            assertThat(result).isInstanceOf(FilterResult.Substitute.class);
            var substitute = (FilterResult.Substitute) result;
            assertThat(substitute.canonical()).isEqualTo("unknown");
        }

        @Test
        void shouldSubstituteUnknownForWhitespaceOnlyValue() {
            FilterResult result = filter.filter("   ", ctx);

            assertThat(result).isInstanceOf(FilterResult.Substitute.class);
            var substitute = (FilterResult.Substitute) result;
            assertThat(substitute.canonical()).isEqualTo("unknown");
        }
    }

    @Nested
    class WhenValueIsTooShort {

        @Test
        void shouldSubstituteUnknown() {
            FilterResult result = filter.filter("a", ctx);

            assertThat(result).isInstanceOf(FilterResult.Substitute.class);
            var substitute = (FilterResult.Substitute) result;
            assertThat(substitute.canonical()).isEqualTo("unknown");
        }
    }

    @Nested
    class WhenValueIsTooLong {

        @Test
        void shouldSubstituteUnknown() {
            String longValue = "a".repeat(51);
            FilterResult result = filter.filter(longValue, ctx);

            assertThat(result).isInstanceOf(FilterResult.Substitute.class);
            var substitute = (FilterResult.Substitute) result;
            assertThat(substitute.canonical()).isEqualTo("unknown");
        }
    }

    @Nested
    class WhenValueHasInvalidCharacters {

        @Test
        void shouldSubstituteUnknownForUppercase() {
            FilterResult result = filter.filter("Calm", ctx);

            assertThat(result).isInstanceOf(FilterResult.Substitute.class);
            var substitute = (FilterResult.Substitute) result;
            assertThat(substitute.canonical()).isEqualTo("unknown");
        }

        @Test
        void shouldSubstituteUnknownForSpaces() {
            FilterResult result = filter.filter("very calm", ctx);

            assertThat(result).isInstanceOf(FilterResult.Substitute.class);
            var substitute = (FilterResult.Substitute) result;
            assertThat(substitute.canonical()).isEqualTo("unknown");
        }

        @Test
        void shouldSubstituteUnknownForStartingWithNumber() {
            FilterResult result = filter.filter("1calm", ctx);

            assertThat(result).isInstanceOf(FilterResult.Substitute.class);
            var substitute = (FilterResult.Substitute) result;
            assertThat(substitute.canonical()).isEqualTo("unknown");
        }

        @Test
        void shouldSubstituteUnknownForSpecialCharacters() {
            FilterResult result = filter.filter("calm-mood", ctx);

            assertThat(result).isInstanceOf(FilterResult.Substitute.class);
            var substitute = (FilterResult.Substitute) result;
            assertThat(substitute.canonical()).isEqualTo("unknown");
        }
    }

    @Nested
    class WhenValueIsAtBoundary {

        @Test
        void shouldDeferTwoCharacterValue() {
            FilterResult result = filter.filter("ab", ctx);

            assertThat(result).isInstanceOf(FilterResult.Defer.class);
            assertThat(((FilterResult.Defer) result).reason()).contains("passed syntax");
        }

        @Test
        void shouldDeferFiftyCharacterValue() {
            String fiftyChars = "a".repeat(50);
            FilterResult result = filter.filter(fiftyChars, ctx);

            assertThat(result).isInstanceOf(FilterResult.Defer.class);
            assertThat(((FilterResult.Defer) result).reason()).contains("passed syntax");
        }

        @Test
        void shouldDeferValueWithNumbers() {
            FilterResult result = filter.filter("mood2024", ctx);

            assertThat(result).isInstanceOf(FilterResult.Defer.class);
            assertThat(((FilterResult.Defer) result).reason()).contains("passed syntax");
        }
    }
}
