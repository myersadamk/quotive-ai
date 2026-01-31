package io.github.myersadamk.quotive.domain.label.filter;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.myersadamk.quotive.config.TaxonomyConfig;
import io.github.myersadamk.quotive.domain.label.filter.LabelResponseFilter.FilterResult;
import io.github.myersadamk.quotive.domain.label.taxonomy.RuntimeTaxonomy;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LabelResponseFilterPipelineTest {

    @Mock
    RuntimeTaxonomy runtimeTaxonomy;

    @Mock
    TaxonomyConfig.PillarConfig pillarConfig;

    FilterContext ctx;

    @BeforeEach
    void setUp() {
        ctx = new FilterContext(UUID.randomUUID(), "mood", pillarConfig, runtimeTaxonomy);
    }

    @Nested
    class WhenFirstFilterAccepts {

        @Test
        void shouldShortCircuitAndReturnAccept() {
            LabelResponseFilter acceptFilter = (value, c) -> new FilterResult.Accept(value);
            LabelResponseFilter neverCalled = (value, c) -> {
                throw new AssertionError("Should not be called");
            };

            var runner = new LabelResponseFilterPipeline(List.of(acceptFilter, neverCalled));

            FilterResult result = runner.run("calm", ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
        }
    }

    @Nested
    class WhenFirstFilterSubstitutes {

        @Test
        void shouldShortCircuitAndReturnSubstitute() {
            LabelResponseFilter substituteFilter = (value, c) -> new FilterResult.Substitute(value, "canonical");
            LabelResponseFilter neverCalled = (value, c) -> {
                throw new AssertionError("Should not be called");
            };

            var runner = new LabelResponseFilterPipeline(List.of(substituteFilter, neverCalled));

            FilterResult result = runner.run("original", ctx);

            assertThat(result).isInstanceOf(FilterResult.Substitute.class);
            assertThat(((FilterResult.Substitute) result).canonical()).isEqualTo("canonical");
        }
    }

    @Nested
    class WhenFilterDefers {

        @Test
        void shouldContinueToNextFilter() {
            LabelResponseFilter deferFilter = (value, c) -> new FilterResult.Defer("can't handle");
            LabelResponseFilter acceptFilter = (value, c) -> new FilterResult.Accept(value);

            var runner = new LabelResponseFilterPipeline(List.of(deferFilter, acceptFilter));

            FilterResult result = runner.run("value", ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
        }
    }

    @Nested
    class WhenFilterRejects {

        @Test
        void shouldStopChainAndReturnReject() {
            LabelResponseFilter rejectFilter = (value, c) -> new FilterResult.Reject("definitively bad");
            LabelResponseFilter neverCalled = (value, c) -> {
                throw new AssertionError("Should not be called");
            };

            var runner = new LabelResponseFilterPipeline(List.of(rejectFilter, neverCalled));

            FilterResult result = runner.run("value", ctx);

            assertThat(result).isInstanceOf(FilterResult.Reject.class);
            assertThat(((FilterResult.Reject) result).reason()).isEqualTo("definitively bad");
        }
    }

    @Nested
    class WhenAllFiltersDefer {

        @Test
        void shouldReturnLastDefer() {
            LabelResponseFilter defer1 = (value, c) -> new FilterResult.Defer("reason1");
            LabelResponseFilter defer2 = (value, c) -> new FilterResult.Defer("reason2");

            var runner = new LabelResponseFilterPipeline(List.of(defer1, defer2));

            FilterResult result = runner.run("value", ctx);

            assertThat(result).isInstanceOf(FilterResult.Defer.class);
            assertThat(((FilterResult.Defer) result).reason()).isEqualTo("reason2");
        }
    }

    @Nested
    class WhenChainIsEmpty {

        @Test
        void shouldReturnReject() {
            var runner = new LabelResponseFilterPipeline(List.of());

            FilterResult result = runner.run("value", ctx);

            assertThat(result).isInstanceOf(FilterResult.Reject.class);
        }
    }
}
