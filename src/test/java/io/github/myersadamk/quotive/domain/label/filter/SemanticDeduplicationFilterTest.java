package io.github.myersadamk.quotive.domain.label.filter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import io.github.myersadamk.quotive.config.TaxonomyConfig.GrowthConfig;
import io.github.myersadamk.quotive.config.TaxonomyConfig.GrowthMode;
import io.github.myersadamk.quotive.config.TaxonomyConfig.PillarConfig;
import io.github.myersadamk.quotive.data.repository.LabelSubstitutionRepository.CachedSubstitution;
import io.github.myersadamk.quotive.domain.label.filter.LabelResponseFilter.FilterResult;
import io.github.myersadamk.quotive.domain.label.taxonomy.LabelEmbeddingService;
import io.github.myersadamk.quotive.domain.label.taxonomy.LabelEmbeddingService.SimilarityMatch;
import io.github.myersadamk.quotive.domain.label.taxonomy.RuntimeTaxonomy;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
@DisplayName("SemanticDeduplicationFilter")
class SemanticDeduplicationFilterTest {

    @Mock
    LabelEmbeddingService labelEmbeddingService;

    @Mock
    RuntimeTaxonomy runtimeTaxonomy;

    SemanticDeduplicationFilter filter;

    @BeforeEach
    void setUp() {
        filter = new SemanticDeduplicationFilter(labelEmbeddingService);
    }

    @Nested
    @DisplayName("When pillar is not growable (hypothetical fixed mode)")
    class WhenPillarNotGrowable {

        // Note: All production pillars are now unlimited, but we test fixed mode
        // behavior to ensure the filter handles it correctly if configured

        @Test
        @DisplayName("Should substitute when similar canonical label found")
        void shouldSubstituteWhenSimilarFound() {
            // Given - hypothetical fixed pillar with similar existing label
            var pillarConfig = new PillarConfig(
                    "TestPillar", "desc", new GrowthConfig(GrowthMode.FIXED, null, null), null, List.of());
            var ctx = new FilterContext(UUID.randomUUID(), "testpillar", pillarConfig, runtimeTaxonomy);

            when(labelEmbeddingService.findCachedSubstitution("testpillar", "modernera"))
                    .thenReturn(Optional.empty());
            when(labelEmbeddingService.findNearestInPillar("testpillar", "modernera"))
                    .thenReturn(Optional.of(new SimilarityMatch(UUID.randomUUID(), "modern", 0.95)));
            when(labelEmbeddingService.getEffectiveSimilarityThreshold("testpillar"))
                    .thenReturn(0.80);

            // When
            var result = filter.filter("modernera", ctx);

            // Then - should substitute with canonical value
            assertThat(result).isInstanceOf(FilterResult.Substitute.class);
            var substitute = (FilterResult.Substitute) result;
            assertThat(substitute.original()).isEqualTo("modernera");
            assertThat(substitute.canonical()).isEqualTo("modern");
        }

        @Test
        @DisplayName("Should reject when no similar canonical label found")
        void shouldRejectWhenNoSimilarFound() {
            // Given - hypothetical fixed pillar with no similar label
            var pillarConfig = new PillarConfig(
                    "TestPillar", "desc", new GrowthConfig(GrowthMode.FIXED, null, null), null, List.of());
            var ctx = new FilterContext(UUID.randomUUID(), "testpillar", pillarConfig, runtimeTaxonomy);

            when(labelEmbeddingService.findCachedSubstitution("testpillar", "prehistoric"))
                    .thenReturn(Optional.empty());
            when(labelEmbeddingService.findNearestInPillar("testpillar", "prehistoric"))
                    .thenReturn(Optional.of(new SimilarityMatch(UUID.randomUUID(), "ancient", 0.45)));
            when(labelEmbeddingService.getEffectiveSimilarityThreshold("testpillar"))
                    .thenReturn(0.80);

            // When
            var result = filter.filter("prehistoric", ctx);

            // Then - should reject since no canonical match and pillar is not growable
            assertThat(result).isInstanceOf(FilterResult.Reject.class);
            assertThat(((FilterResult.Reject) result).reason()).contains("not growable");
        }

        @Test
        @DisplayName("Should reject when no embeddings exist")
        void shouldRejectWhenNoEmbeddings() {
            // Given - hypothetical fixed pillar with no embeddings
            var pillarConfig = new PillarConfig(
                    "TestPillar", "desc", new GrowthConfig(GrowthMode.FIXED, null, null), null, List.of());
            var ctx = new FilterContext(UUID.randomUUID(), "testpillar", pillarConfig, runtimeTaxonomy);

            when(labelEmbeddingService.findCachedSubstitution("testpillar", "modern"))
                    .thenReturn(Optional.empty());
            when(labelEmbeddingService.findNearestInPillar("testpillar", "modern"))
                    .thenReturn(Optional.empty());

            // When
            var result = filter.filter("modern", ctx);

            // Then - should reject since no embeddings and pillar is not growable
            assertThat(result).isInstanceOf(FilterResult.Reject.class);
            assertThat(((FilterResult.Reject) result).reason()).contains("not growable");
        }
    }

    @Nested
    @DisplayName("When substitution is cached")
    class WhenSubstitutionCached {

        @Test
        @DisplayName("Should return cached substitution immediately")
        void shouldReturnCachedSubstitution() {
            // Given - cached substitution exists
            var pillarConfig =
                    new PillarConfig("Mood", "desc", new GrowthConfig(GrowthMode.CAPPED, 80, null), null, List.of());
            var ctx = new FilterContext(UUID.randomUUID(), "mood", pillarConfig, runtimeTaxonomy);
            var cached = new CachedSubstitution("ecstatic", "happy", 0.87, 42);
            when(labelEmbeddingService.findCachedSubstitution("mood", "ecstatic"))
                    .thenReturn(Optional.of(cached));

            // When
            var result = filter.filter("ecstatic", ctx);

            // Then - should substitute with cached canonical value without embedding lookup
            assertThat(result).isInstanceOf(FilterResult.Substitute.class);
            var substitute = (FilterResult.Substitute) result;
            assertThat(substitute.original()).isEqualTo("ecstatic");
            assertThat(substitute.canonical()).isEqualTo("happy");
        }
    }

    @Nested
    @DisplayName("When no embeddings exist in pillar")
    class WhenNoEmbeddingsExist {

        @Test
        @DisplayName("Should defer to allow new value for growable pillar")
        void shouldDeferWhenNoEmbeddings() {
            // Given - growable pillar with no embeddings
            var pillarConfig =
                    new PillarConfig("Mood", "desc", new GrowthConfig(GrowthMode.CAPPED, 80, null), null, List.of());
            var ctx = new FilterContext(UUID.randomUUID(), "mood", pillarConfig, runtimeTaxonomy);
            when(labelEmbeddingService.findCachedSubstitution("mood", "hopeful"))
                    .thenReturn(Optional.empty());
            when(labelEmbeddingService.findNearestInPillar("mood", "hopeful")).thenReturn(Optional.empty());

            // When
            var result = filter.filter("hopeful", ctx);

            // Then - defer so NewValueAcceptanceFilter can add it
            assertThat(result).isInstanceOf(FilterResult.Defer.class);
            assertThat(((FilterResult.Defer) result).reason()).contains("no embeddings");
        }
    }

    @Nested
    @DisplayName("When similarity is above threshold")
    class WhenAboveThreshold {

        @Test
        @DisplayName("Should substitute with canonical value")
        void shouldSubstituteWithCanonical() {
            // Given - growable pillar with similar existing label
            var pillarConfig =
                    new PillarConfig("Mood", "desc", new GrowthConfig(GrowthMode.CAPPED, 80, null), null, List.of());
            var ctx = new FilterContext(UUID.randomUUID(), "mood", pillarConfig, runtimeTaxonomy);
            var canonicalId = UUID.randomUUID();

            when(labelEmbeddingService.findCachedSubstitution("mood", "hopeful"))
                    .thenReturn(Optional.empty());
            when(labelEmbeddingService.findNearestInPillar("mood", "hopeful"))
                    .thenReturn(Optional.of(new SimilarityMatch(canonicalId, "optimistic", 0.92)));
            when(labelEmbeddingService.getEffectiveSimilarityThreshold("mood")).thenReturn(0.85);

            // When - "hopeful" is 92% similar to "optimistic", above 85% threshold
            var result = filter.filter("hopeful", ctx);

            // Then - should substitute
            assertThat(result).isInstanceOf(FilterResult.Substitute.class);
            var substitute = (FilterResult.Substitute) result;
            assertThat(substitute.original()).isEqualTo("hopeful");
            assertThat(substitute.canonical()).isEqualTo("optimistic");
        }

        @Test
        @DisplayName("Should substitute when exactly at threshold")
        void shouldSubstituteWhenExactlyAtThreshold() {
            // Given
            var pillarConfig =
                    new PillarConfig("Mood", "desc", new GrowthConfig(GrowthMode.CAPPED, 80, null), null, List.of());
            var ctx = new FilterContext(UUID.randomUUID(), "mood", pillarConfig, runtimeTaxonomy);

            when(labelEmbeddingService.findCachedSubstitution("mood", "peaceful"))
                    .thenReturn(Optional.empty());
            when(labelEmbeddingService.findNearestInPillar("mood", "peaceful"))
                    .thenReturn(Optional.of(new SimilarityMatch(UUID.randomUUID(), "calm", 0.80)));
            when(labelEmbeddingService.getEffectiveSimilarityThreshold("mood")).thenReturn(0.80);

            // When - exactly at threshold
            var result = filter.filter("peaceful", ctx);

            // Then - should substitute (>= threshold)
            assertThat(result).isInstanceOf(FilterResult.Substitute.class);
        }
    }

    @Nested
    @DisplayName("When similarity is below threshold")
    class WhenBelowThreshold {

        @Test
        @DisplayName("Should defer to allow new value for growable pillar")
        void shouldDeferBelowThreshold() {
            // Given - value is different enough to be genuinely new
            var pillarConfig =
                    new PillarConfig("Mood", "desc", new GrowthConfig(GrowthMode.CAPPED, 80, null), null, List.of());
            var ctx = new FilterContext(UUID.randomUUID(), "mood", pillarConfig, runtimeTaxonomy);

            when(labelEmbeddingService.findCachedSubstitution("mood", "melancholic"))
                    .thenReturn(Optional.empty());
            when(labelEmbeddingService.findNearestInPillar("mood", "melancholic"))
                    .thenReturn(Optional.of(new SimilarityMatch(UUID.randomUUID(), "calm", 0.45)));
            when(labelEmbeddingService.getEffectiveSimilarityThreshold("mood")).thenReturn(0.78);

            // When - "melancholic" is only 45% similar to "calm", below 78% threshold
            var result = filter.filter("melancholic", ctx);

            // Then - defer so NewValueAcceptanceFilter can add it
            assertThat(result).isInstanceOf(FilterResult.Defer.class);
            assertThat(((FilterResult.Defer) result).reason()).contains("below similarity threshold");
        }

        @Test
        @DisplayName("Should defer when just below threshold")
        void shouldDeferWhenJustBelowThreshold() {
            // Given
            var pillarConfig =
                    new PillarConfig("Mood", "desc", new GrowthConfig(GrowthMode.CAPPED, 80, null), null, List.of());
            var ctx = new FilterContext(UUID.randomUUID(), "mood", pillarConfig, runtimeTaxonomy);

            when(labelEmbeddingService.findCachedSubstitution("mood", "excited"))
                    .thenReturn(Optional.empty());
            when(labelEmbeddingService.findNearestInPillar("mood", "excited"))
                    .thenReturn(Optional.of(new SimilarityMatch(UUID.randomUUID(), "energetic", 0.799)));
            when(labelEmbeddingService.getEffectiveSimilarityThreshold("mood")).thenReturn(0.80);

            // When - 0.799 is just below 0.80 threshold
            var result = filter.filter("excited", ctx);

            // Then - should defer (not substitute)
            assertThat(result).isInstanceOf(FilterResult.Defer.class);
        }
    }

    @Nested
    @DisplayName("With unlimited pillar")
    class WithUnlimitedPillar {

        @Test
        @DisplayName("Should still perform semantic check")
        void shouldPerformSemanticCheck() {
            // Given - unlimited pillar
            var pillarConfig = new PillarConfig(
                    "Topic", "desc", new GrowthConfig(GrowthMode.UNLIMITED, null, 200), null, List.of());
            var ctx = new FilterContext(UUID.randomUUID(), "topic", pillarConfig, runtimeTaxonomy);

            when(labelEmbeddingService.findCachedSubstitution("topic", "resilience"))
                    .thenReturn(Optional.empty());
            when(labelEmbeddingService.findNearestInPillar("topic", "resilience"))
                    .thenReturn(Optional.of(new SimilarityMatch(UUID.randomUUID(), "perseverance", 0.88)));
            when(labelEmbeddingService.getEffectiveSimilarityThreshold("topic")).thenReturn(0.85);

            // When
            var result = filter.filter("resilience", ctx);

            // Then - should substitute (unlimited pillars still use semantic dedupe)
            assertThat(result).isInstanceOf(FilterResult.Substitute.class);
        }
    }
}
