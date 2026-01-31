package io.github.myersadamk.quotive.domain.label.taxonomy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.myersadamk.quotive.config.TaxonomyConfig;
import io.github.myersadamk.quotive.config.TaxonomyConfig.GrowthConfig;
import io.github.myersadamk.quotive.config.TaxonomyConfig.GrowthMode;
import io.github.myersadamk.quotive.config.TaxonomyConfig.PillarConfig;
import io.github.myersadamk.quotive.config.TaxonomyConfig.PillarSimilarityConfig;
import io.github.myersadamk.quotive.config.TaxonomyConfig.SimilarityConfig;
import io.github.myersadamk.quotive.data.repository.LabelEmbeddingRepository;
import io.github.myersadamk.quotive.data.repository.LabelEmbeddingRepository.NearestMatch;
import io.github.myersadamk.quotive.data.repository.LabelSubstitutionRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;

@ExtendWith(MockitoExtension.class)
@DisplayName("LabelEmbeddingService")
class LabelEmbeddingServiceTest {

    @Mock
    EmbeddingModel embeddingModel;

    @Mock
    LabelEmbeddingRepository embeddingRepository;

    @Mock
    LabelSubstitutionRepository substitutionRepository;

    @Mock
    TaxonomyConfig taxonomyConfig;

    @Mock
    RuntimeTaxonomy runtimeTaxonomy;

    LabelEmbeddingService service;

    @BeforeEach
    void setUp() {
        service = new LabelEmbeddingService(
                embeddingModel, embeddingRepository, substitutionRepository, taxonomyConfig, runtimeTaxonomy);
    }

    @Nested
    @DisplayName("findNearestInPillar()")
    class FindNearestInPillar {

        @Test
        @DisplayName("Should return nearest match when found")
        void shouldReturnNearestMatch() {
            // Given
            var labelId = UUID.randomUUID();
            var embedding = new float[] {0.1f, 0.2f, 0.3f};
            mockEmbeddingCall("calm", embedding);
            when(embeddingRepository.findNearest("mood", embedding))
                    .thenReturn(Optional.of(new NearestMatch(labelId, "serene", 0.95)));

            // When
            var result = service.findNearestInPillar("mood", "calm");

            // Then
            assertThat(result).isPresent();
            assertThat(result.get().labelId()).isEqualTo(labelId);
            assertThat(result.get().value()).isEqualTo("serene");
            assertThat(result.get().similarity()).isEqualTo(0.95);
        }

        @Test
        @DisplayName("Should return empty when no match found")
        void shouldReturnEmptyWhenNoMatch() {
            // Given
            var embedding = new float[] {0.1f, 0.2f, 0.3f};
            mockEmbeddingCall("calm", embedding);
            when(embeddingRepository.findNearest("mood", embedding)).thenReturn(Optional.empty());

            // When
            var result = service.findNearestInPillar("mood", "calm");

            // Then
            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("getEffectiveSimilarityThreshold()")
    class GetEffectiveThreshold {

        @Test
        @DisplayName("Should return 1.0 for fixed pillars")
        void shouldReturn1ForFixedPillars() {
            // Given - fixed pillar
            var pillarConfig =
                    new PillarConfig("Season", "desc", new GrowthConfig(GrowthMode.FIXED, null, null), null, List.of());
            when(taxonomyConfig.getPillar("era")).thenReturn(pillarConfig);

            // When
            var threshold = service.getEffectiveSimilarityThreshold("era");

            // Then
            assertThat(threshold).isEqualTo(1.0);
        }

        @Test
        @DisplayName("Should return 1.0 for unknown pillars")
        void shouldReturn1ForUnknownPillars() {
            // Given
            when(taxonomyConfig.getPillar("unknown")).thenReturn(null);

            // When
            var threshold = service.getEffectiveSimilarityThreshold("unknown");

            // Then
            assertThat(threshold).isEqualTo(1.0);
        }

        @Test
        @DisplayName("Should calculate dynamic threshold for capped pillars")
        void shouldCalculateDynamicThresholdForCapped() {
            // Given - mood pillar with 40 values, cap 80, base 0.78, adjustment 0.15
            var growthConfig = new GrowthConfig(GrowthMode.CAPPED, 80, null);
            var similarityConfig = new PillarSimilarityConfig(0.78);
            var pillarConfig = new PillarConfig("Mood", "desc", growthConfig, similarityConfig, List.of());
            var globalSimilarity = new SimilarityConfig("mxbai-embed-large", 0.82, 0.15);

            when(taxonomyConfig.getPillar("mood")).thenReturn(pillarConfig);
            when(taxonomyConfig.getEffectiveSimilarityConfig()).thenReturn(globalSimilarity);
            when(runtimeTaxonomy.getAllowedValues("mood"))
                    .thenReturn(Set.of(
                            "calm",
                            "serene",
                            "joyful",
                            "happy",
                            "sad",
                            "angry",
                            "anxious",
                            "hopeful",
                            "melancholic",
                            "energetic",
                            "peaceful",
                            "content",
                            "restless",
                            "nostalgic",
                            "excited",
                            "bored",
                            "curious",
                            "thoughtful",
                            "inspired",
                            "determined",
                            "v21",
                            "v22",
                            "v23",
                            "v24",
                            "v25",
                            "v26",
                            "v27",
                            "v28",
                            "v29",
                            "v30",
                            "v31",
                            "v32",
                            "v33",
                            "v34",
                            "v35",
                            "v36",
                            "v37",
                            "v38",
                            "v39",
                            "v40"));

            // When - 40 values, 50% fill
            var threshold = service.getEffectiveSimilarityThreshold("mood");

            // Then - 0.78 - (40/80) * 0.15 = 0.78 - 0.075 = 0.705
            assertThat(threshold).isCloseTo(0.705, within(0.001));
        }

        @Test
        @DisplayName("Should use default base threshold if pillar has no similarity config")
        void shouldUseDefaultBaseThreshold() {
            // Given - pillar without similarity config
            var growthConfig = new GrowthConfig(GrowthMode.CAPPED, 100, null);
            var pillarConfig = new PillarConfig("Test", "desc", growthConfig, null, List.of());
            var globalSimilarity = new SimilarityConfig("mxbai-embed-large", 0.82, 0.15);

            when(taxonomyConfig.getPillar("test")).thenReturn(pillarConfig);
            when(taxonomyConfig.getEffectiveSimilarityConfig()).thenReturn(globalSimilarity);
            when(runtimeTaxonomy.getAllowedValues("test")).thenReturn(Set.of());

            // When - 0 values
            var threshold = service.getEffectiveSimilarityThreshold("test");

            // Then - uses default 0.82
            assertThat(threshold).isEqualTo(0.82);
        }

        @Test
        @DisplayName("Should use soft target for unlimited pillars")
        void shouldUseSoftTargetForUnlimited() {
            // Given - unlimited pillar with soft target 200, 100 values
            var growthConfig = new GrowthConfig(GrowthMode.UNLIMITED, null, 200);
            var similarityConfig = new PillarSimilarityConfig(0.85);
            var pillarConfig = new PillarConfig("Topic", "desc", growthConfig, similarityConfig, List.of());
            var globalSimilarity = new SimilarityConfig("mxbai-embed-large", 0.82, 0.15);

            when(taxonomyConfig.getPillar("topic")).thenReturn(pillarConfig);
            when(taxonomyConfig.getEffectiveSimilarityConfig()).thenReturn(globalSimilarity);

            // Create 100 values
            var values = new java.util.HashSet<String>();
            for (int i = 0; i < 100; i++) {
                values.add("value" + i);
            }
            when(runtimeTaxonomy.getAllowedValues("topic")).thenReturn(values);

            // When - 100 values, 50% of soft target
            var threshold = service.getEffectiveSimilarityThreshold("topic");

            // Then - 0.85 - (100/200) * 0.15 = 0.85 - 0.075 = 0.775
            assertThat(threshold).isCloseTo(0.775, within(0.001));
        }

        @Test
        @DisplayName("Should cap fill ratio at 1.0")
        void shouldCapFillRatioAt1() {
            // Given - pillar over capacity (100 values, cap 80)
            var growthConfig = new GrowthConfig(GrowthMode.CAPPED, 80, null);
            var similarityConfig = new PillarSimilarityConfig(0.78);
            var pillarConfig = new PillarConfig("Mood", "desc", growthConfig, similarityConfig, List.of());
            var globalSimilarity = new SimilarityConfig("mxbai-embed-large", 0.82, 0.15);

            when(taxonomyConfig.getPillar("mood")).thenReturn(pillarConfig);
            when(taxonomyConfig.getEffectiveSimilarityConfig()).thenReturn(globalSimilarity);

            var values = new java.util.HashSet<String>();
            for (int i = 0; i < 100; i++) {
                values.add("value" + i);
            }
            when(runtimeTaxonomy.getAllowedValues("mood")).thenReturn(values);

            // When
            var threshold = service.getEffectiveSimilarityThreshold("mood");

            // Then - fill ratio capped at 1.0: 0.78 - 1.0 * 0.15 = 0.63
            assertThat(threshold).isCloseTo(0.63, within(0.001));
        }
    }

    @Nested
    @DisplayName("ensureEmbedding()")
    class EnsureEmbedding {

        @Test
        @DisplayName("Should skip if embedding already exists")
        void shouldSkipIfExists() {
            // Given
            var labelId = UUID.randomUUID();
            when(embeddingRepository.exists(labelId)).thenReturn(true);

            // When
            service.ensureEmbedding(labelId, "calm");

            // Then - no embedding generated or saved
            verify(embeddingModel, never()).call(any(EmbeddingRequest.class));
            verify(embeddingRepository, never()).save(any(), any(), any());
        }

        @Test
        @DisplayName("Should generate and save embedding if not exists")
        void shouldGenerateAndSaveIfNotExists() {
            // Given
            var labelId = UUID.randomUUID();
            var embedding = new float[] {0.1f, 0.2f, 0.3f};
            var globalSimilarity = new SimilarityConfig("mxbai-embed-large", 0.82, 0.15);

            when(embeddingRepository.exists(labelId)).thenReturn(false);
            mockEmbeddingCall("calm", embedding);
            when(taxonomyConfig.getEffectiveSimilarityConfig()).thenReturn(globalSimilarity);
            when(embeddingRepository.save(labelId, embedding, "mxbai-embed-large"))
                    .thenReturn(1);

            // When
            service.ensureEmbedding(labelId, "calm");

            // Then
            verify(embeddingRepository).save(labelId, embedding, "mxbai-embed-large");
        }
    }

    @Nested
    @DisplayName("backfillMissing()")
    class BackfillMissing {

        @Test
        @DisplayName("Should return zero counts when no labels missing")
        void shouldReturnZeroWhenNoMissing() {
            // Given
            when(embeddingRepository.findLabelIdsMissingEmbedding()).thenReturn(new LinkedHashMap<>());

            // When
            var result = service.backfillMissing();

            // Then
            assertThat(result.success()).isEqualTo(0);
            assertThat(result.failed()).isEqualTo(0);
        }

        @Test
        @DisplayName("Should backfill all missing labels")
        void shouldBackfillAllMissing() {
            // Given
            var id1 = UUID.randomUUID();
            var id2 = UUID.randomUUID();
            var missing = new LinkedHashMap<UUID, String>();
            missing.put(id1, "calm");
            missing.put(id2, "serene");

            var embedding = new float[] {0.1f, 0.2f};
            var globalSimilarity = new SimilarityConfig("mxbai-embed-large", 0.82, 0.15);

            when(embeddingRepository.findLabelIdsMissingEmbedding()).thenReturn(missing);
            when(embeddingRepository.exists(id1)).thenReturn(false);
            when(embeddingRepository.exists(id2)).thenReturn(false);
            mockEmbeddingCall("any", embedding); // Single mock for any embedding call
            when(taxonomyConfig.getEffectiveSimilarityConfig()).thenReturn(globalSimilarity);
            when(embeddingRepository.save(any(), any(), any())).thenReturn(1);

            // When
            var result = service.backfillMissing();

            // Then
            assertThat(result.success()).isEqualTo(2);
            assertThat(result.failed()).isEqualTo(0);
        }
    }

    @Nested
    @DisplayName("getPillarStats()")
    class GetPillarStats {

        @Test
        @DisplayName("Should return stats for capped pillar")
        void shouldReturnStatsForCappedPillar() {
            // Given
            var growthConfig = new GrowthConfig(GrowthMode.CAPPED, 80, null);
            var similarityConfig = new PillarSimilarityConfig(0.78);
            var pillarConfig = new PillarConfig("Mood", "desc", growthConfig, similarityConfig, List.of());
            var globalSimilarity = new SimilarityConfig("mxbai-embed-large", 0.82, 0.15);

            when(taxonomyConfig.getPillar("mood")).thenReturn(pillarConfig);
            when(taxonomyConfig.getEffectiveSimilarityConfig()).thenReturn(globalSimilarity);
            when(runtimeTaxonomy.getAllowedValues("mood")).thenReturn(Set.of("calm", "serene", "joyful"));
            when(embeddingRepository.countByPillar("mood")).thenReturn(3L);

            // When
            var stats = service.getPillarStats("mood");

            // Then
            assertThat(stats.pillar()).isEqualTo("mood");
            assertThat(stats.totalLabels()).isEqualTo(3);
            assertThat(stats.embeddingCount()).isEqualTo(3);
            assertThat(stats.cap()).isEqualTo(80);
            assertThat(stats.isFullyCovered()).isTrue();
        }

        @Test
        @DisplayName("Should return null cap for unlimited pillar")
        void shouldReturnNullCapForUnlimited() {
            // Given
            var growthConfig = new GrowthConfig(GrowthMode.UNLIMITED, null, 200);
            var pillarConfig = new PillarConfig("Topic", "desc", growthConfig, null, List.of());
            var globalSimilarity = new SimilarityConfig("mxbai-embed-large", 0.82, 0.15);

            when(taxonomyConfig.getPillar("topic")).thenReturn(pillarConfig);
            when(taxonomyConfig.getEffectiveSimilarityConfig()).thenReturn(globalSimilarity);
            when(runtimeTaxonomy.getAllowedValues("topic")).thenReturn(Set.of("wisdom"));
            when(embeddingRepository.countByPillar("topic")).thenReturn(0L);

            // When
            var stats = service.getPillarStats("topic");

            // Then
            assertThat(stats.cap()).isNull();
            assertThat(stats.isFullyCovered()).isFalse();
        }
    }

    void mockEmbeddingCall(String text, float[] embedding) {
        var embeddingResult = new Embedding(embedding, 0);
        var response = new EmbeddingResponse(List.of(embeddingResult));
        when(embeddingModel.call(any(EmbeddingRequest.class))).thenReturn(response);
    }
}
