package io.github.myersadamk.quotive.domain.quote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.myersadamk.quotive.config.LabelingConfig;
import io.github.myersadamk.quotive.config.TaxonomyConfig;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.data.repository.QuoteRepository;
import io.github.myersadamk.quotive.domain.label.*;
import io.github.myersadamk.quotive.domain.quote.QuoteLabelingService.LabelingStats;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import io.github.myersadamk.quotive.domain.quote.model.QuoteAndLabelEdge;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class QuoteLabelingServiceTest {

    static final UUID QUOTE_ID_1 = UUID.randomUUID();
    static final UUID QUOTE_ID_2 = UUID.randomUUID();
    static final UUID LABEL_ID = UUID.randomUUID();

    @Mock
    QuoteRepository quoteRepository;

    @Mock
    Labeler labeler;

    @Mock
    LabelRegistry labelRegistry;

    @Mock
    LabelingConfig labelingConfig;

    @Mock
    TaxonomyConfig taxonomyConfig;

    @Captor
    ArgumentCaptor<LabelingRequest> requestCaptor;

    @Captor
    ArgumentCaptor<List<QuoteAndLabelEdge>> edgeCaptor;

    QuoteLabelingService service;

    @BeforeEach
    void setUp() {
        when(labelingConfig.concurrency()).thenReturn(2);
        // Note: batchSize() is stubbed individually in each test that needs it
        service = new QuoteLabelingService(quoteRepository, labeler, labelRegistry, labelingConfig, taxonomyConfig);
    }

    Entity<UUID, Quote> createQuoteEntity(UUID id) {
        var quote =
                Quote.builder().text("Test quote " + id).authorName("Author").build();
        return new Entity<>(id, quote, EntityMetadata.builder().build());
    }

    @Nested
    class WhenNoPillarsToProcess {

        @Test
        void shouldReturnEmptyStatsWhenAllPillarsExcluded() {
            // Given - taxonomy has mood and tone, but both are excluded
            when(taxonomyConfig.pillarNames()).thenReturn(List.of("mood", "tone"));

            // When - include all (empty list) but exclude both
            LabelingStats stats = service.label(List.of(), List.of("mood", "tone"), LabelingMode.MISSING_ONLY, 100);

            // Then - exits early, no repository calls since no pillars to process
            assertThat(stats.quotesProcessed()).isZero();
            assertThat(stats.labelsAssigned()).isZero();
            verify(quoteRepository, never()).findQuotesMissingPillarLabels(anyList(), anyInt());
        }
    }

    @Nested
    class WhenNoQuotesFound {

        @Test
        void shouldReturnEmptyStatsInMissingOnlyMode() {
            // Given - batchSize is 10, so first batch fetches 10
            when(labelingConfig.batchSize()).thenReturn(10);
            when(taxonomyConfig.pillarNames()).thenReturn(List.of("mood"));
            when(quoteRepository.findQuotesMissingPillarLabels(List.of("mood"), 10))
                    .thenReturn(List.of());

            // When
            LabelingStats stats = service.label(List.of(), List.of(), LabelingMode.MISSING_ONLY, 100);

            // Then
            assertThat(stats.quotesProcessed()).isZero();
            assertThat(stats.labelsAssigned()).isZero();
            verify(labeler, never()).label(any());
        }

        @Test
        void shouldReturnEmptyStatsInAllMode() {
            // Given - batchSize is 10, so first batch fetches 10
            when(labelingConfig.batchSize()).thenReturn(10);
            when(taxonomyConfig.pillarNames()).thenReturn(List.of("mood"));
            when(quoteRepository.findAll(10, 0)).thenReturn(List.of());

            // When
            LabelingStats stats = service.label(List.of(), List.of(), LabelingMode.ALL, 100);

            // Then
            assertThat(stats.quotesProcessed()).isZero();
            verify(labeler, never()).label(any());
        }
    }

    @Nested
    class PillarResolution {

        @Test
        void shouldUseAllPillarsWhenIncludeListEmpty() {
            // Given - batchSize is 10
            when(labelingConfig.batchSize()).thenReturn(10);
            when(taxonomyConfig.pillarNames()).thenReturn(List.of("mood", "tone", "theme"));
            when(quoteRepository.findQuotesMissingPillarLabels(List.of("mood", "theme", "tone"), 10))
                    .thenReturn(List.of());

            // When
            service.label(List.of(), List.of(), LabelingMode.MISSING_ONLY, 100);

            // Then - should query with all pillars (sorted), first batch size is 10
            verify(quoteRepository).findQuotesMissingPillarLabels(List.of("mood", "theme", "tone"), 10);
        }

        @Test
        void shouldUseOnlyIncludedPillars() {
            // Given - batchSize is 10
            when(labelingConfig.batchSize()).thenReturn(10);
            when(taxonomyConfig.pillarNames()).thenReturn(List.of("mood", "tone", "theme"));
            when(quoteRepository.findQuotesMissingPillarLabels(List.of("mood"), 10))
                    .thenReturn(List.of());

            // When - only include mood
            service.label(List.of("mood"), List.of(), LabelingMode.MISSING_ONLY, 100);

            // Then
            verify(quoteRepository).findQuotesMissingPillarLabels(List.of("mood"), 10);
        }

        @Test
        void shouldExcludePillarsFromIncludeList() {
            // Given - batchSize is 10
            when(labelingConfig.batchSize()).thenReturn(10);
            when(taxonomyConfig.pillarNames()).thenReturn(List.of("mood", "tone", "theme"));
            when(quoteRepository.findQuotesMissingPillarLabels(List.of("mood"), 10))
                    .thenReturn(List.of());

            // When - include mood and tone, exclude tone
            service.label(List.of("mood", "tone"), List.of("tone"), LabelingMode.MISSING_ONLY, 100);

            // Then - only mood remains, first batch size is 10
            verify(quoteRepository).findQuotesMissingPillarLabels(List.of("mood"), 10);
        }
    }

    @Nested
    class LabelingOrchestration {

        @Test
        void shouldCreateRequestForEachQuotePillarCombination() {
            // Given - 2 quotes, 2 pillars = 4 requests, batchSize 10
            var quote1 = createQuoteEntity(QUOTE_ID_1);
            var quote2 = createQuoteEntity(QUOTE_ID_2);

            when(labelingConfig.batchSize()).thenReturn(10);
            when(taxonomyConfig.pillarNames()).thenReturn(List.of("mood", "tone"));
            when(quoteRepository.findQuotesMissingPillarLabels(List.of("mood", "tone"), 10))
                    .thenReturn(List.of(quote1, quote2));
            when(labeler.label(any())).thenReturn(LabelingResult.failure(QUOTE_ID_1, "mood", "test"));

            // When
            service.label(List.of(), List.of(), LabelingMode.MISSING_ONLY, 100);

            // Then - 4 labeling calls (2 quotes × 2 pillars)
            verify(labeler, times(4)).label(requestCaptor.capture());

            var requests = requestCaptor.getAllValues();
            assertThat(requests).hasSize(4);

            // Verify all combinations present
            var combinations = requests.stream()
                    .map(r -> r.quote().id() + ":" + r.pillar())
                    .toList();
            assertThat(combinations)
                    .containsExactlyInAnyOrder(
                            QUOTE_ID_1 + ":mood", QUOTE_ID_1 + ":tone", QUOTE_ID_2 + ":mood", QUOTE_ID_2 + ":tone");
        }

        @Test
        void shouldCountSuccessesAndFailures() {
            // Given - batchSize 10
            var quote = createQuoteEntity(QUOTE_ID_1);

            when(labelingConfig.batchSize()).thenReturn(10);
            when(taxonomyConfig.pillarNames()).thenReturn(List.of("mood", "tone"));
            when(quoteRepository.findQuotesMissingPillarLabels(List.of("mood", "tone"), 10))
                    .thenReturn(List.of(quote));
            when(labelRegistry.registerLabel("mood.calm")).thenReturn(LABEL_ID);
            when(labelingConfig.modelName()).thenReturn("llama3");
            when(labelingConfig.modelVersion()).thenReturn("v1");

            // First call succeeds, second fails
            when(labeler.label(any()))
                    .thenReturn(LabelingResult.success(QUOTE_ID_1, "mood", "calm", false, "The quote is calm"))
                    .thenReturn(LabelingResult.failure(QUOTE_ID_1, "tone", "LLM timeout"));

            // When
            LabelingStats stats = service.label(List.of(), List.of(), LabelingMode.MISSING_ONLY, 100);

            // Then
            assertThat(stats.quotesProcessed()).isEqualTo(1);
            assertThat(stats.labelsAssigned()).isEqualTo(1);
            assertThat(stats.failures()).isEqualTo(1);
        }

        @Test
        void shouldTrackNewLabels() {
            // Given - batchSize 10
            var quote = createQuoteEntity(QUOTE_ID_1);

            when(labelingConfig.batchSize()).thenReturn(10);
            when(taxonomyConfig.pillarNames()).thenReturn(List.of("mood"));
            when(quoteRepository.findQuotesMissingPillarLabels(List.of("mood"), 10))
                    .thenReturn(List.of(quote));
            when(labelRegistry.registerLabel("mood.serene")).thenReturn(LABEL_ID);
            when(labelingConfig.modelName()).thenReturn("llama3");
            when(labelingConfig.modelVersion()).thenReturn("v1");

            // Label with isNewLabel = true
            when(labeler.label(any()))
                    .thenReturn(LabelingResult.success(QUOTE_ID_1, "mood", "serene", true, "A serene mood"));

            // When
            LabelingStats stats = service.label(List.of(), List.of(), LabelingMode.MISSING_ONLY, 100);

            // Then
            assertThat(stats.newLabelsCreated()).isEqualTo(1);
        }
    }

    @Nested
    class Persistence {

        @Test
        void shouldPersistEdgeForSuccessfulLabel() {
            // Given - batchSize 10
            var quote = createQuoteEntity(QUOTE_ID_1);

            when(labelingConfig.batchSize()).thenReturn(10);
            when(taxonomyConfig.pillarNames()).thenReturn(List.of("mood"));
            when(quoteRepository.findQuotesMissingPillarLabels(List.of("mood"), 10))
                    .thenReturn(List.of(quote));
            when(labelRegistry.registerLabel("mood.calm")).thenReturn(LABEL_ID);
            when(labelingConfig.modelName()).thenReturn("llama3");
            when(labelingConfig.modelVersion()).thenReturn("v1");

            when(labeler.label(any()))
                    .thenReturn(LabelingResult.success(QUOTE_ID_1, "mood", "calm", false, "Calm mood detected"));

            // When
            service.label(List.of(), List.of(), LabelingMode.MISSING_ONLY, 100);

            // Then
            verify(labelRegistry).registerLabel("mood.calm");
            verify(labelRegistry).persistEdge(edgeCaptor.capture());

            var edges = edgeCaptor.getValue();
            assertThat(edges).hasSize(1);
            assertThat(edges.get(0).quoteId()).isEqualTo(QUOTE_ID_1);
            assertThat(edges.get(0).labelId()).isEqualTo(LABEL_ID);
            assertThat(edges.get(0).modelName()).isEqualTo("llama3");
            assertThat(edges.get(0).modelVersion()).isEqualTo("v1");
        }

        @Test
        void shouldNotPersistEdgeForFailedLabel() {
            // Given - batchSize 10
            var quote = createQuoteEntity(QUOTE_ID_1);

            when(labelingConfig.batchSize()).thenReturn(10);
            when(taxonomyConfig.pillarNames()).thenReturn(List.of("mood"));
            when(quoteRepository.findQuotesMissingPillarLabels(List.of("mood"), 10))
                    .thenReturn(List.of(quote));

            when(labeler.label(any())).thenReturn(LabelingResult.failure(QUOTE_ID_1, "mood", "error"));

            // When
            service.label(List.of(), List.of(), LabelingMode.MISSING_ONLY, 100);

            // Then - no persistence calls
            verify(labelRegistry, never()).registerLabel(any());
            verify(labelRegistry, never()).persistEdge(any());
        }
    }

    @Nested
    class ModeSelection {

        @Test
        void shouldUseFindQuotesMissingPillarLabelsForMissingOnlyMode() {
            // Given
            when(taxonomyConfig.pillarNames()).thenReturn(List.of("mood"));
            when(labelingConfig.batchSize()).thenReturn(10);
            when(quoteRepository.findQuotesMissingPillarLabels(List.of("mood"), 10))
                    .thenReturn(List.of());

            // When
            service.label(List.of(), List.of(), LabelingMode.MISSING_ONLY, 50);

            // Then - first batch fetches up to batchSize (10)
            verify(quoteRepository).findQuotesMissingPillarLabels(List.of("mood"), 10);
            verify(quoteRepository, never()).findAll(anyInt(), anyInt());
        }

        @Test
        void shouldUseFindAllForAllMode() {
            // Given
            when(taxonomyConfig.pillarNames()).thenReturn(List.of("mood"));
            when(labelingConfig.batchSize()).thenReturn(10);
            when(quoteRepository.findAll(10, 0)).thenReturn(List.of());

            // When
            service.label(List.of(), List.of(), LabelingMode.ALL, 50);

            // Then - first batch fetches up to batchSize (10)
            verify(quoteRepository).findAll(10, 0);
            verify(quoteRepository, never()).findQuotesMissingPillarLabels(anyList(), anyInt());
        }
    }

    @Nested
    class BatchProcessing {

        @Test
        void shouldProcessQuotesInSingleBatchWhenLimitSmallerThanBatchSize() {
            // Given - request 5 quotes with batchSize=10
            var quote1 = createQuoteEntity(QUOTE_ID_1);
            var quote2 = createQuoteEntity(QUOTE_ID_2);

            when(labelingConfig.batchSize()).thenReturn(10);
            when(taxonomyConfig.pillarNames()).thenReturn(List.of("mood"));
            when(quoteRepository.findQuotesMissingPillarLabels(List.of("mood"), 5))
                    .thenReturn(List.of(quote1, quote2));
            when(labelRegistry.registerLabel("mood.calm")).thenReturn(LABEL_ID);
            when(labelingConfig.modelName()).thenReturn("llama3");
            when(labelingConfig.modelVersion()).thenReturn("v1");
            when(labeler.label(any()))
                    .thenReturn(LabelingResult.success(QUOTE_ID_1, "mood", "calm", false, "rationale"));

            // When
            LabelingStats stats = service.label(List.of(), List.of(), LabelingMode.MISSING_ONLY, 5);

            // Then - only one repository call for the single batch
            verify(quoteRepository, times(1)).findQuotesMissingPillarLabels(List.of("mood"), 5);
            assertThat(stats.quotesProcessed()).isEqualTo(2);
        }

        @Test
        void shouldProcessQuotesInMultipleBatchesWhenLimitLargerThanBatchSize() {
            // Given - request 25 quotes with batchSize=10 (should fetch 3 batches: 10, 10, 5)
            var batch1Quotes = List.of(
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()));

            var batch2Quotes = List.of(
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()));

            var batch3Quotes = List.of(
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()));

            when(labelingConfig.batchSize()).thenReturn(10);
            when(taxonomyConfig.pillarNames()).thenReturn(List.of("mood"));
            when(labelRegistry.registerLabel("mood.calm")).thenReturn(LABEL_ID);
            when(labelingConfig.modelName()).thenReturn("llama3");
            when(labelingConfig.modelVersion()).thenReturn("v1");

            // First batch: fetch 10, second batch: fetch 10, third batch: fetch 5
            when(quoteRepository.findQuotesMissingPillarLabels(List.of("mood"), 10))
                    .thenReturn(batch1Quotes)
                    .thenReturn(batch2Quotes);
            when(quoteRepository.findQuotesMissingPillarLabels(List.of("mood"), 5))
                    .thenReturn(batch3Quotes);

            when(labeler.label(any()))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "mood", "calm", false, "rationale"));

            // When
            LabelingStats stats = service.label(List.of(), List.of(), LabelingMode.MISSING_ONLY, 25);

            // Then - three repository calls (batches of 10, 10, 5)
            verify(quoteRepository, times(2)).findQuotesMissingPillarLabels(List.of("mood"), 10);
            verify(quoteRepository, times(1)).findQuotesMissingPillarLabels(List.of("mood"), 5);

            // All 25 quotes processed
            assertThat(stats.quotesProcessed()).isEqualTo(25);
            assertThat(stats.labelsAssigned()).isEqualTo(25);
        }

        @Test
        void shouldStopWhenQuotesExhaustedBeforeLimit() {
            // Given - request 100 quotes but only 15 exist (batch size = 10)
            var batch1 = List.of(
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()));

            var batch2 = List.of(
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()));

            when(labelingConfig.batchSize()).thenReturn(10);
            when(taxonomyConfig.pillarNames()).thenReturn(List.of("mood"));
            when(labelRegistry.registerLabel("mood.calm")).thenReturn(LABEL_ID);
            when(labelingConfig.modelName()).thenReturn("llama3");
            when(labelingConfig.modelVersion()).thenReturn("v1");

            // First call returns 10, second returns 5 (partial batch signals exhaustion)
            when(quoteRepository.findQuotesMissingPillarLabels(List.of("mood"), 10))
                    .thenReturn(batch1)
                    .thenReturn(batch2);

            when(labeler.label(any()))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "mood", "calm", false, "rationale"));

            // When
            LabelingStats stats = service.label(List.of(), List.of(), LabelingMode.MISSING_ONLY, 100);

            // Then - only two batches fetched (stopped when partial batch returned)
            verify(quoteRepository, times(2)).findQuotesMissingPillarLabels(List.of("mood"), 10);

            // Only 15 quotes processed (not 100)
            assertThat(stats.quotesProcessed()).isEqualTo(15);
            assertThat(stats.labelsAssigned()).isEqualTo(15);
        }

        @Test
        void shouldAggregateStatisticsAcrossMultipleBatches() {
            // Given - 2 full batches (10 each) with mixed success/failure
            var batch1 = List.of(
                    createQuoteEntity(QUOTE_ID_1),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()));

            var batch2 = List.of(
                    createQuoteEntity(QUOTE_ID_2),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()));

            when(labelingConfig.batchSize()).thenReturn(10);
            when(taxonomyConfig.pillarNames()).thenReturn(List.of("mood", "tone"));
            when(labelRegistry.registerLabel(any())).thenReturn(LABEL_ID);
            when(labelingConfig.modelName()).thenReturn("llama3");
            when(labelingConfig.modelVersion()).thenReturn("v1");

            // Return two full batches, then empty
            when(quoteRepository.findQuotesMissingPillarLabels(List.of("mood", "tone"), 10))
                    .thenReturn(batch1)
                    .thenReturn(batch2)
                    .thenReturn(List.of());

            // Simplified: all labels succeed except we track 1 new label in batch1
            when(labeler.label(any()))
                    .thenReturn(LabelingResult.success(QUOTE_ID_1, "mood", "calm", true, "r1")) // new label
                    .thenReturn(LabelingResult.success(QUOTE_ID_1, "tone", "casual", false, "r2"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "mood", "calm", false, "r"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "tone", "casual", false, "r"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "mood", "calm", false, "r"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "tone", "casual", false, "r"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "mood", "calm", false, "r"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "tone", "casual", false, "r"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "mood", "calm", false, "r"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "tone", "casual", false, "r"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "mood", "calm", false, "r"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "tone", "casual", false, "r"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "mood", "calm", false, "r"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "tone", "casual", false, "r"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "mood", "calm", false, "r"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "tone", "casual", false, "r"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "mood", "calm", false, "r"))
                    .thenReturn(LabelingResult.failure(UUID.randomUUID(), "tone", "error")) // 1 failure
                    // Batch 2 - all succeed
                    .thenReturn(LabelingResult.success(QUOTE_ID_2, "mood", "energetic", false, "r3"))
                    .thenReturn(LabelingResult.success(QUOTE_ID_2, "tone", "formal", false, "r4"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "mood", "calm", false, "r"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "tone", "casual", false, "r"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "mood", "calm", false, "r"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "tone", "casual", false, "r"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "mood", "calm", false, "r"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "tone", "casual", false, "r"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "mood", "calm", false, "r"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "tone", "casual", false, "r"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "mood", "calm", false, "r"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "tone", "casual", false, "r"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "mood", "calm", false, "r"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "tone", "casual", false, "r"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "mood", "calm", false, "r"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "tone", "casual", false, "r"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "mood", "calm", false, "r"))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "tone", "casual", false, "r"));

            // When
            LabelingStats stats = service.label(List.of(), List.of(), LabelingMode.MISSING_ONLY, 20);

            // Then - statistics aggregated across both batches
            // 20 quotes × 2 pillars = 40 labeling attempts
            // 39 successes, 1 failure, 1 new label
            assertThat(stats.quotesProcessed()).isEqualTo(20); // 20 quotes total
            assertThat(stats.labelsAssigned()).isEqualTo(39); // 39 successes
            assertThat(stats.newLabelsCreated()).isEqualTo(1); // 1 new label
            assertThat(stats.failures()).isEqualTo(1); // 1 failure
        }

        @Test
        void shouldRespectBatchSizeFromConfig() {
            // Given - custom batch size of 5, return batch then empty (exhausted)
            var batch = List.of(
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()),
                    createQuoteEntity(UUID.randomUUID()));

            when(labelingConfig.batchSize()).thenReturn(5); // Custom batch size
            when(taxonomyConfig.pillarNames()).thenReturn(List.of("mood"));
            // First call returns 5, second call returns empty (no more quotes)
            when(quoteRepository.findQuotesMissingPillarLabels(List.of("mood"), 5))
                    .thenReturn(batch)
                    .thenReturn(List.of());
            when(labelRegistry.registerLabel("mood.calm")).thenReturn(LABEL_ID);
            when(labelingConfig.modelName()).thenReturn("llama3");
            when(labelingConfig.modelVersion()).thenReturn("v1");
            when(labeler.label(any()))
                    .thenReturn(LabelingResult.success(UUID.randomUUID(), "mood", "calm", false, "rationale"));

            // When - request 100 but only 5 quotes available
            service.label(List.of(), List.of(), LabelingMode.MISSING_ONLY, 100);

            // Then - first call uses batchSize=5, second call also uses 5 (but returns empty)
            verify(quoteRepository, times(2)).findQuotesMissingPillarLabels(List.of("mood"), 5);
        }
    }
}
