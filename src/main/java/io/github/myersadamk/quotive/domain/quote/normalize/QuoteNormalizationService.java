package io.github.myersadamk.quotive.domain.quote.normalize;

import io.github.myersadamk.quotive.data.repository.QuoteRepository;
import io.github.myersadamk.quotive.domain.quote.normalize.model.NormalizedQuote;
import io.github.myersadamk.quotive.domain.quote.normalize.repository.NormalizationRepository;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Orchestrates quote normalization using the correction pipeline.
 *
 * <p>Responsibilities:
 * <ul>
 *   <li>Select quotes in batches
 *   <li>Process each quote through NormalizationPipeline
 *   <li>Apply confidence thresholds to determine status
 *   <li>Persist normalizations via NormalizationRepository
 *   <li>Update quote.text for APPLIED normalizations
 *   <li>Return statistics
 * </ul>
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class QuoteNormalizationService {

    public static final BigDecimal AUTO_APPLY_THRESHOLD = new BigDecimal("0.9");
    private final QuoteRepository quoteRepository;
    private final NormalizationRepository normalizationRepository;
    private final NormalizationPipeline normalizationPipeline;

    /**
     * Normalize quotes.
     *
     * @param limit maximum quotes to process
     * @return statistics about the normalization run
     */
    public NormalizationStats normalize(int limit) {
        var quotes = quoteRepository.findAll(limit, 0);

        if (quotes.isEmpty()) {
            return new NormalizationStats(0, 0, 0, 0);
        }

        var runId = UUID.randomUUID();
        int quotesProcessed = 0;
        int applied = 0;
        int pending = 0;
        int rejected = 0;

        for (var quoteEntity : quotes) {
            var context = NormalizationContext.builder()
                    .quote(quoteEntity.data())
                    .currentText(quoteEntity.data().text())
                    .accumulated(List.of())
                    .flaggedForLlm(false)
                    .build();

            var pipelineResult = normalizationPipeline.process(context);
            quotesProcessed++;

            if (pipelineResult.rejected()) {
                rejected++;
                continue;
            }

            if (pipelineResult.normalizations().isEmpty()) {
                continue;
            }

            // Process each correction
            for (var correction : pipelineResult.normalizations()) {
                var status = determineStatus(correction.confidence());

                var correctionEntity = NormalizedQuote.builder()
                        .runId(runId)
                        .quoteId(quoteEntity.id())
                        .originalText(pipelineResult.originalText())
                        .normalizedText(pipelineResult.finalText())
                        .changes(correction.changes())
                        .confidence(correction.confidence())
                        .source(correction.filterName())
                        .status(status)
                        .build();

                normalizationRepository.save(correctionEntity);

                if (status == NormalizationStatus.APPLIED) {
                    quoteRepository.updateText(quoteEntity.id(), pipelineResult.finalText());
                    applied++;
                } else if (status == NormalizationStatus.PENDING) {
                    pending++;
                }
            }
        }

        return new NormalizationStats(quotesProcessed, applied, pending, rejected);
    }

    private NormalizationStatus determineStatus(BigDecimal confidence) {
        // Rule-based normalizations (null confidence) are auto-applied
        if (confidence == null) {
            return NormalizationStatus.APPLIED;
        }

        // High confidence: auto-apply
        if (confidence.compareTo(AUTO_APPLY_THRESHOLD) >= 0) {

            return NormalizationStatus.APPLIED;
        }

        // Low confidence: pending review
        return NormalizationStatus.PENDING;
    }

    /**
     * Statistics from a normalization run.
     *
     * @param quotesProcessed number of quotes that were processed
     * @param applied number of normalizations applied
     * @param pending number of normalizations pending review
     * @param rejected number of quotes rejected
     */
    @Schema(description = "Statistics from a normalization run")
    public record NormalizationStats(
            @Schema(description = "Total quotes processed", example = "100") int quotesProcessed,
            @Schema(description = "normalizations auto-applied (high confidence)", example = "45") int applied,
            @Schema(description = "normalizations pending manual review", example = "12") int pending,
            @Schema(description = "Quotes rejected from processing", example = "5") int rejected) {}
}
