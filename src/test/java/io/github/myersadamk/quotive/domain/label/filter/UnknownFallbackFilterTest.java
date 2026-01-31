package io.github.myersadamk.quotive.domain.label.filter;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.myersadamk.quotive.config.TaxonomyConfig;
import io.github.myersadamk.quotive.domain.label.filter.LabelResponseFilter.FilterResult;
import io.github.myersadamk.quotive.domain.label.taxonomy.RuntimeTaxonomy;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UnknownFallbackFilterTest {

    @Mock
    RuntimeTaxonomy runtimeTaxonomy;

    @Mock
    TaxonomyConfig.PillarConfig pillarConfig;

    UnknownFallbackFilter filter;
    FilterContext ctx;

    @BeforeEach
    void setUp() {
        filter = new UnknownFallbackFilter();
        ctx = new FilterContext(UUID.randomUUID(), "mood", pillarConfig, runtimeTaxonomy);
    }

    @Test
    void shouldAlwaysSubstituteWithUnknown() {
        FilterResult result = filter.filter("anything", ctx);

        assertThat(result).isInstanceOf(FilterResult.Substitute.class);
        var substitute = (FilterResult.Substitute) result;
        assertThat(substitute.original()).isEqualTo("anything");
        assertThat(substitute.canonical()).isEqualTo("unknown");
    }

    @Test
    void shouldHandleEmptyValue() {
        FilterResult result = filter.filter("", ctx);

        assertThat(result).isInstanceOf(FilterResult.Substitute.class);
        assertThat(((FilterResult.Substitute) result).canonical()).isEqualTo("unknown");
    }
}
