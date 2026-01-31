package io.github.myersadamk.quotive.domain.label.filter;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.myersadamk.quotive.domain.label.filter.LabelResponseFilter.FilterResult;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class LabelResponseFilterTest {

    @Nested
    class FilterResultTest {

        @Test
        void acceptShouldContainValue() {
            var result = new FilterResult.Accept("calm");
            assertThat(result.value()).isEqualTo("calm");
        }

        @Test
        void substituteShouldContainOriginalAndCanonical() {
            var result = new FilterResult.Substitute("optimistic", "hopeful");
            assertThat(result.original()).isEqualTo("optimistic");
            assertThat(result.canonical()).isEqualTo("hopeful");
        }

        @Test
        void deferShouldContainReason() {
            var result = new FilterResult.Defer("not my concern");
            assertThat(result.reason()).isEqualTo("not my concern");
        }

        @Test
        void rejectShouldContainReason() {
            var result = new FilterResult.Reject("too short");
            assertThat(result.reason()).isEqualTo("too short");
        }

        @Test
        void sealedHierarchyShouldAllowPatternMatching() {
            FilterResult result = new FilterResult.Accept("calm");

            String value =
                    switch (result) {
                        case FilterResult.Accept a -> a.value();
                        case FilterResult.Substitute s -> s.canonical();
                        case FilterResult.Defer d -> "deferred";
                        case FilterResult.Reject r -> "rejected";
                    };

            assertThat(value).isEqualTo("calm");
        }
    }
}
