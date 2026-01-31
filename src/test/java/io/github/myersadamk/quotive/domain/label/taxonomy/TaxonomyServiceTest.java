package io.github.myersadamk.quotive.domain.label.taxonomy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import io.github.myersadamk.quotive.config.TaxonomyConfig;
import io.github.myersadamk.quotive.data.repository.LabelEmbeddingRepository.SimilarPair;
import io.github.myersadamk.quotive.data.repository.QuoteLabelRepository;
import io.github.myersadamk.quotive.domain.label.taxonomy.LabelEmbeddingService.PillarStats;
import io.github.myersadamk.quotive.domain.label.taxonomy.model.DuplicatePair;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for TaxonomyService domain translation.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("TaxonomyService")
class TaxonomyServiceTest {

    @Mock
    LabelEmbeddingService labelEmbeddingService;

    @Mock
    LabelMergeService labelMergeService;

    @Mock
    RuntimeTaxonomy runtimeTaxonomy;

    @Mock
    TaxonomyConfig taxonomyConfig;

    @Mock
    QuoteLabelRepository quoteLabelRepository;

    TaxonomyService taxonomyService;

    @BeforeEach
    void setUp() {
        taxonomyService =
                new TaxonomyService(labelEmbeddingService, labelMergeService, runtimeTaxonomy, quoteLabelRepository);
    }

    @Nested
    @DisplayName("getDuplicatePairs")
    class GetDuplicatePairs {

        @Test
        @DisplayName("should translate similar pairs to domain model with confidence levels")
        void shouldTranslateToDomainModel() {
            // Given
            var labelId1 = UUID.randomUUID();
            var labelId2 = UUID.randomUUID();
            var rawPair = new SimilarPair(labelId1, labelId2, "Morality", "Morals", 0.94);

            when(labelEmbeddingService.findSimilarPairs("topic", 0.90)).thenReturn(List.of(rawPair));
            when(quoteLabelRepository.countByLabelId(labelId1)).thenReturn(25L);
            when(quoteLabelRepository.countByLabelId(labelId2)).thenReturn(17L);

            // When
            List<DuplicatePair> pairs = taxonomyService.getDuplicatePairs("topic", DuplicateConfidence.HIGH);

            // Then
            assertThat(pairs).hasSize(1);
            var pair = pairs.get(0);
            assertThat(pair.label1().displayName()).isEqualTo("Morality");
            assertThat(pair.label2().displayName()).isEqualTo("Morals");
            assertThat(pair.likelihood()).isEqualTo(DuplicateConfidence.HIGH);
            assertThat(pair.quotesImpacted()).isEqualTo(42); // 25 + 17
        }

        @Test
        @DisplayName("should classify issue type as DERIVATIONAL for word derivations")
        void shouldClassifyDerivational() {
            // Given - "Morality" vs "Morals" (derivational)
            var labelId1 = UUID.randomUUID();
            var labelId2 = UUID.randomUUID();
            var rawPair = new SimilarPair(labelId1, labelId2, "Morality", "Morals", 0.94);

            when(labelEmbeddingService.findSimilarPairs("topic", 0.90)).thenReturn(List.of(rawPair));
            when(quoteLabelRepository.countByLabelId(labelId1)).thenReturn(10L);
            when(quoteLabelRepository.countByLabelId(labelId2)).thenReturn(10L);

            // When
            List<DuplicatePair> pairs = taxonomyService.getDuplicatePairs("topic", DuplicateConfidence.HIGH);

            // Then
            assertThat(pairs.get(0).issueType()).isEqualTo(DuplicateIssueType.DERIVATIONAL);
        }

        @Test
        @DisplayName("should classify issue type as SINGULAR_PLURAL for singular/plural pairs")
        void shouldClassifySingularPlural() {
            // Given - "Artist" vs "Artists"
            var labelId1 = UUID.randomUUID();
            var labelId2 = UUID.randomUUID();
            var rawPair = new SimilarPair(labelId1, labelId2, "Artist", "Artists", 0.95);

            when(labelEmbeddingService.findSimilarPairs("audience", 0.90)).thenReturn(List.of(rawPair));
            when(quoteLabelRepository.countByLabelId(labelId1)).thenReturn(10L);
            when(quoteLabelRepository.countByLabelId(labelId2)).thenReturn(10L);

            // When
            List<DuplicatePair> pairs = taxonomyService.getDuplicatePairs("audience", DuplicateConfidence.HIGH);

            // Then
            assertThat(pairs.get(0).issueType()).isEqualTo(DuplicateIssueType.SINGULAR_PLURAL);
        }

        @Test
        @DisplayName("should classify issue type as SEMANTIC for semantically similar words")
        void shouldClassifySemantic() {
            // Given - "Revenge" vs "Vengeance" (semantically similar but different words)
            var labelId1 = UUID.randomUUID();
            var labelId2 = UUID.randomUUID();
            var rawPair = new SimilarPair(labelId1, labelId2, "Revenge", "Vengeance", 0.91);

            when(labelEmbeddingService.findSimilarPairs("topic", 0.90)).thenReturn(List.of(rawPair));
            when(quoteLabelRepository.countByLabelId(labelId1)).thenReturn(10L);
            when(quoteLabelRepository.countByLabelId(labelId2)).thenReturn(10L);

            // When
            List<DuplicatePair> pairs = taxonomyService.getDuplicatePairs("topic", DuplicateConfidence.HIGH);

            // Then
            assertThat(pairs.get(0).issueType()).isEqualTo(DuplicateIssueType.SEMANTIC);
        }

        @Test
        @DisplayName("should suggest canonical as the shorter label")
        void shouldSuggestCanonicalAsShorterLabel() {
            // Given - "Traveling" vs "Travel"
            var labelId1 = UUID.randomUUID();
            var labelId2 = UUID.randomUUID();
            var rawPair = new SimilarPair(labelId1, labelId2, "Traveling", "Travel", 0.95);

            when(labelEmbeddingService.findSimilarPairs("topic", 0.90)).thenReturn(List.of(rawPair));
            when(quoteLabelRepository.countByLabelId(labelId1)).thenReturn(10L);
            when(quoteLabelRepository.countByLabelId(labelId2)).thenReturn(10L);

            // When
            List<DuplicatePair> pairs = taxonomyService.getDuplicatePairs("topic", DuplicateConfidence.HIGH);

            // Then - "Travel" (shorter) should be suggested canonical
            assertThat(pairs.get(0).suggestedCanonical().displayName()).isEqualTo("Travel");
        }
    }

    @Nested
    @DisplayName("getTaxonomyHealth")
    class GetTaxonomyHealth {

        @Test
        @DisplayName("should aggregate stats across all categories")
        void shouldAggregateStats() {
            // Given
            when(runtimeTaxonomy.getSeedConfig()).thenReturn(taxonomyConfig);
            when(taxonomyConfig.pillarNames()).thenReturn(List.of("mood", "topic"));
            when(labelEmbeddingService.getPillarStats("mood")).thenReturn(new PillarStats("mood", 98, 98, 0.82, 80));
            when(labelEmbeddingService.getPillarStats("topic"))
                    .thenReturn(new PillarStats("topic", 753, 750, 0.87, null));
            when(labelEmbeddingService.findSimilarPairs("mood", 0.80)).thenReturn(List.of());
            when(labelEmbeddingService.findSimilarPairs("topic", 0.80))
                    .thenReturn(List.of(
                            new SimilarPair(UUID.randomUUID(), UUID.randomUUID(), "A", "B", 0.85),
                            new SimilarPair(UUID.randomUUID(), UUID.randomUUID(), "C", "D", 0.82)));

            // When
            var health = taxonomyService.getTaxonomyHealth();

            // Then
            assertThat(health.totalLabels()).isEqualTo(851); // 98 + 753
            assertThat(health.suspectedDuplicates()).isEqualTo(2);
            assertThat(health.categories()).hasSize(2);
        }
    }
}
