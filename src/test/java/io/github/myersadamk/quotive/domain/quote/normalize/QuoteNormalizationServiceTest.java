package io.github.myersadamk.quotive.domain.quote.normalize;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.data.repository.QuoteRepository;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import io.github.myersadamk.quotive.domain.quote.normalize.QuoteNormalizationService.NormalizationStats;
import io.github.myersadamk.quotive.domain.quote.normalize.model.NormalizedQuote;
import io.github.myersadamk.quotive.domain.quote.normalize.repository.NormalizationRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
@DisplayName("QuoteNormalizationService")
class QuoteNormalizationServiceTest {

    @Mock
    QuoteRepository quoteRepository;

    @Mock
    NormalizationRepository normalizationRepository;

    @Mock
    NormalizationPipeline normalizationPipeline;

    @Captor
    ArgumentCaptor<NormalizedQuote> correctionCaptor;

    @InjectMocks
    QuoteNormalizationService service;

    Entity<UUID, Quote> createQuoteEntity(UUID id, String text) {
        var quote = Quote.builder().text(text).authorName("Test Author").build();
        return new Entity<>(id, quote, EntityMetadata.builder().build());
    }

    @Nested
    @DisplayName("normalize")
    class Normalize {

        @Test
        @DisplayName("should return empty stats when no quotes found")
        void shouldReturnEmptyStatsWhenNoQuotesFound() {
            // Given
            when(quoteRepository.findAll(10, 0)).thenReturn(List.of());

            // When
            NormalizationStats stats = service.normalize(10);

            // Then
            assertThat(stats.quotesProcessed()).isZero();
            assertThat(stats.applied()).isZero();
            assertThat(stats.pending()).isZero();
            assertThat(stats.rejected()).isZero();
            verify(normalizationPipeline, never()).process(any());
        }

        @Test
        @DisplayName("should apply correction when no normalizations needed")
        void shouldApplyCorrectionWhenNonormalizationsNeeded() {
            // Given
            var quoteId = UUID.randomUUID();
            var quote = createQuoteEntity(quoteId, "Test quote");
            when(quoteRepository.findAll(10, 0)).thenReturn(List.of(quote));

            var pipelineResult = NormalizationPipeline.PipelineResult.builder()
                    .normalizations(List.of())
                    .rejected(false)
                    .originalText("Test quote")
                    .finalText("Test quote")
                    .build();
            when(normalizationPipeline.process(any())).thenReturn(pipelineResult);

            // When
            NormalizationStats stats = service.normalize(10);

            // Then - no changes, so no normalizations to save, quote unchanged
            assertThat(stats.quotesProcessed()).isEqualTo(1);
            assertThat(stats.applied()).isZero();
            assertThat(stats.pending()).isZero();
            assertThat(stats.rejected()).isZero();
            verify(normalizationRepository, never()).save(any());
        }

        @Test
        @DisplayName("should apply high-confidence rule-based correction")
        void shouldApplyHighConfidenceRuleBasedCorrection() {
            // Given
            var quoteId = UUID.randomUUID();
            var quote = createQuoteEntity(quoteId, "Test-quote");
            when(quoteRepository.findAll(10, 0)).thenReturn(List.of(quote));

            var correction = Normalization.builder()
                    .normalizedText("Test — quote")
                    .changes(List.of("Replaced hyphen with em dash"))
                    .confidence(null) // Rule-based = null confidence (implicit 1.0)
                    .filterName("EmDashCorrectionFilter")
                    .build();

            var pipelineResult = NormalizationPipeline.PipelineResult.builder()
                    .normalizations(List.of(correction))
                    .rejected(false)
                    .originalText("Test-quote")
                    .finalText("Test — quote")
                    .build();
            when(normalizationPipeline.process(any())).thenReturn(pipelineResult);

            var savedData = NormalizedQuote.builder()
                    .runId(UUID.randomUUID())
                    .quoteId(quoteId)
                    .originalText("Test-quote")
                    .normalizedText("Test — quote")
                    .changes(List.of("Replaced hyphen with em dash"))
                    .confidence(null)
                    .source("EmDashCorrectionFilter")
                    .status(NormalizationStatus.APPLIED)
                    .build();
            var savedEntity = new Entity<>(
                    UUID.randomUUID(), savedData, EntityMetadata.builder().build());
            when(normalizationRepository.save(any())).thenReturn(savedEntity);

            // When
            NormalizationStats stats = service.normalize(10);

            // Then
            assertThat(stats.quotesProcessed()).isEqualTo(1);
            assertThat(stats.applied()).isEqualTo(1);
            assertThat(stats.pending()).isZero();
            assertThat(stats.rejected()).isZero();

            verify(normalizationRepository).save(correctionCaptor.capture());
            var captured = correctionCaptor.getValue();
            assertThat(captured.quoteId()).isEqualTo(quoteId);
            assertThat(captured.originalText()).isEqualTo("Test-quote");
            assertThat(captured.normalizedText()).isEqualTo("Test — quote");
            assertThat(captured.status()).isEqualTo(NormalizationStatus.APPLIED);
            assertThat(captured.confidence()).isNull(); // Rule-based

            // Verify quote text was updated
            verify(quoteRepository).updateText(eq(quoteId), eq("Test — quote"));
        }

        @Test
        @DisplayName("should set pending status for low-confidence LLM correction")
        void shouldSetPendingStatusForLowConfidenceLlmCorrection() {
            // Given
            var quoteId = UUID.randomUUID();
            var quote = createQuoteEntity(quoteId, "Test quote with error");
            when(quoteRepository.findAll(10, 0)).thenReturn(List.of(quote));

            var correction = Normalization.builder()
                    .normalizedText("Test quote without error")
                    .changes(List.of("Fixed grammar error"))
                    .confidence(new BigDecimal("0.65")) // Below 0.7 threshold
                    .filterName("LlmNormalizationFilter")
                    .build();

            var pipelineResult = NormalizationPipeline.PipelineResult.builder()
                    .normalizations(List.of(correction))
                    .rejected(false)
                    .originalText("Test quote with error")
                    .finalText("Test quote without error")
                    .build();
            when(normalizationPipeline.process(any())).thenReturn(pipelineResult);

            var savedData = NormalizedQuote.builder()
                    .runId(UUID.randomUUID())
                    .quoteId(quoteId)
                    .originalText("Test quote with error")
                    .normalizedText("Test quote without error")
                    .changes(List.of("Fixed grammar error"))
                    .confidence(new BigDecimal("0.65"))
                    .source("LlmNormalizationFilter")
                    .status(NormalizationStatus.PENDING)
                    .build();
            var savedEntity = new Entity<>(
                    UUID.randomUUID(), savedData, EntityMetadata.builder().build());
            when(normalizationRepository.save(any())).thenReturn(savedEntity);

            // When
            NormalizationStats stats = service.normalize(10);

            // Then
            assertThat(stats.quotesProcessed()).isEqualTo(1);
            assertThat(stats.applied()).isZero();
            assertThat(stats.pending()).isEqualTo(1);
            assertThat(stats.rejected()).isZero();

            verify(normalizationRepository).save(correctionCaptor.capture());
            var captured = correctionCaptor.getValue();
            assertThat(captured.status()).isEqualTo(NormalizationStatus.PENDING);

            // Verify quote text was NOT updated (pending review)
            verify(quoteRepository, never()).updateText(any(), any());
        }

        @Test
        @DisplayName("should count rejected quotes")
        void shouldCountRejectedQuotes() {
            // Given
            var quoteId = UUID.randomUUID();
            var quote = createQuoteEntity(quoteId, "Problematic quote");
            when(quoteRepository.findAll(10, 0)).thenReturn(List.of(quote));

            var pipelineResult = NormalizationPipeline.PipelineResult.builder()
                    .normalizations(List.of())
                    .rejected(true)
                    .rejectReason("Contains inappropriate content")
                    .originalText("Problematic quote")
                    .finalText("Problematic quote")
                    .build();
            when(normalizationPipeline.process(any())).thenReturn(pipelineResult);

            // When
            NormalizationStats stats = service.normalize(10);

            // Then
            assertThat(stats.quotesProcessed()).isEqualTo(1);
            assertThat(stats.applied()).isZero();
            assertThat(stats.pending()).isZero();
            assertThat(stats.rejected()).isEqualTo(1);

            // No normalizations saved for rejected quotes
            verify(normalizationRepository, never()).save(any());
            verify(quoteRepository, never()).updateText(any(), any());
        }
    }
}
