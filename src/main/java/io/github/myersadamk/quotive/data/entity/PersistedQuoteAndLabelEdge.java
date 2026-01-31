package io.github.myersadamk.quotive.data.entity;

import java.time.Instant;
import java.util.UUID;
import lombok.Builder;
import org.springframework.lang.Nullable;

/**
 * Persisted quote-label link with database audit metadata.
 * Output counterpart to {@link QuoteAndLabelEdge} with database-generated timestamp.
 *
 * <p><b>Database-managed:</b> createdAt (audit timestamp)
 * <p><b>Business-provided:</b> quoteId, labelId, modelName, modelVersion, confidence, rationale
 */
@Builder
public record PersistedQuoteAndLabelEdge(
        UUID quoteId,
        UUID labelId,
        String modelName,
        String modelVersion,
        Float confidence,
        @Nullable String rationale,
        Instant createdAt) {}
