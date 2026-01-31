package io.github.myersadamk.quotive.api.adapter.rest.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ExportQuotesRequestTest {

    @Nested
    class CompactConstructorDefaults {

        @Test
        void shouldDefaultIncludePillarsToEmptyList() {
            var request = new ExportQuotesRequest(280, null, null);

            assertThat(request.includePillars()).isEmpty();
        }

        @Test
        void shouldDefaultExcludeLabelsToEmptyList() {
            var request = new ExportQuotesRequest(280, List.of("mood"), null);

            assertThat(request.excludeLabels()).isEmpty();
        }

        @Test
        void shouldPreserveProvidedValues() {
            var exclusions = List.of(new ExportQuotesRequest.LabelExclusion("domain", List.of("literature")));
            var request = new ExportQuotesRequest(280, List.of("mood", "tone"), exclusions);

            assertThat(request.maxCharacterCount()).isEqualTo(280);
            assertThat(request.includePillars()).containsExactly("mood", "tone");
            assertThat(request.excludeLabels()).hasSize(1);
        }
    }

    @Nested
    class IncludePillarsHelpers {

        @Test
        void includePillarsSet_shouldReturnImmutableSet() {
            var request = new ExportQuotesRequest(null, List.of("mood", "tone", "mood"), List.of());

            assertThat(request.includePillarsSet()).containsExactlyInAnyOrder("mood", "tone");
        }

        @Test
        void hasIncludePillars_shouldReturnTrueWhenPillarsProvided() {
            var request = new ExportQuotesRequest(null, List.of("mood"), List.of());

            assertThat(request.hasIncludePillars()).isTrue();
        }

        @Test
        void hasIncludePillars_shouldReturnFalseWhenEmpty() {
            var request = new ExportQuotesRequest(null, List.of(), List.of());

            assertThat(request.hasIncludePillars()).isFalse();
        }
    }

    @Nested
    class LabelExclusionTests {

        @Test
        void shouldDefaultLabelsToEmptyList() {
            var exclusion = new ExportQuotesRequest.LabelExclusion("domain", null);

            assertThat(exclusion.labels()).isEmpty();
        }

        @Test
        void fullKeys_shouldPrefixLabelsWithPillar() {
            var exclusion = new ExportQuotesRequest.LabelExclusion("domain", List.of("literature", "poetry"));

            assertThat(exclusion.fullKeys()).containsExactly("domain.literature", "domain.poetry");
        }

        @Test
        void fullKeys_shouldReturnEmptyListWhenNoLabels() {
            var exclusion = new ExportQuotesRequest.LabelExclusion("domain", List.of());

            assertThat(exclusion.fullKeys()).isEmpty();
        }
    }
}
