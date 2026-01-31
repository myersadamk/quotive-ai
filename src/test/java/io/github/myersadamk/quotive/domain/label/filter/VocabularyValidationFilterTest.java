package io.github.myersadamk.quotive.domain.label.filter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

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
class VocabularyValidationFilterTest {

    @Mock
    RuntimeTaxonomy runtimeTaxonomy;

    @Mock
    TaxonomyConfig.PillarConfig pillarConfig;

    VocabularyValidationFilter filter;
    FilterContext ctx;

    @BeforeEach
    void setUp() {
        filter = new VocabularyValidationFilter();
        ctx = new FilterContext(UUID.randomUUID(), "mood", pillarConfig, runtimeTaxonomy);
    }

    @Nested
    class WhenValueExistsInTaxonomy {

        @Test
        void shouldAcceptValue() {
            // Given
            when(runtimeTaxonomy.isValidValue("mood", "calm")).thenReturn(true);

            // When
            FilterResult result = filter.filter("calm", ctx);

            // Then
            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            assertThat(((FilterResult.Accept) result).value()).isEqualTo("calm");
        }
    }

    @Nested
    class WhenValueDoesNotExistInTaxonomy {

        @Test
        void shouldDeferToNextFilter() {
            // Given
            when(runtimeTaxonomy.isValidValue("mood", "nonexistent")).thenReturn(false);

            // When
            FilterResult result = filter.filter("nonexistent", ctx);

            // Then - defer to next filter to handle unknown value
            assertThat(result).isInstanceOf(FilterResult.Defer.class);
            assertThat(((FilterResult.Defer) result).reason()).contains("not in vocabulary");
        }
    }
}
