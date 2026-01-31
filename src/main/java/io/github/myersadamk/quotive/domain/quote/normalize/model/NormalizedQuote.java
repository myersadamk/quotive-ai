package io.github.myersadamk.quotive.domain.quote.normalize.model;

import io.github.myersadamk.quotive.domain.quote.normalize.NormalizationStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.Builder;
import org.springframework.lang.Nullable;

/**
 * Domain record for a normalized quote.
 *
 * <p>Represents the outcome of running a quote through the normalization pipeline.
 * Wrapped in {@code Entity<UUID, NormalizedQuote>} for persistence with ID and audit metadata.
 *
 * @param runId groups normalizations by run
 * @param quoteId the quote that was normalized
 * @param originalText text before normalization
 * @param normalizedText text after normalization
 * @param changes human-readable change descriptions
 * @param confidence LLM confidence (null for rule-based)
 * @param source filter class name that generated this normalization
 * @param status current status
 * @param reviewedAt when reviewed (domain-specific, not generic audit)
 * @param appliedAt when applied (domain-specific, not generic audit)
 */
@Builder
public record NormalizedQuote(
        UUID runId,
        UUID quoteId,
        String originalText,
        String normalizedText,
        List<String> changes,
        @Nullable BigDecimal confidence,
        String source,
        NormalizationStatus status,
        @Nullable Instant reviewedAt,
        @Nullable Instant appliedAt) {

    public NormalizedQuote {
        if (changes == null) changes = List.of();
    }
}
