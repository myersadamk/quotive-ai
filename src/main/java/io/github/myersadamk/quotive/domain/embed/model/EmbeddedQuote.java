package io.github.myersadamk.quotive.domain.embed.model;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.Builder;

/**
 * Result of embedding enrichment - vector representation of a quote.
 * Used for semantic similarity search via pgvector.
 */
@Builder
public record EmbeddedQuote(
        UUID entityId,
        String sourceName,
        String sourceVersion,
        int dimension,
        List<Float> embedding,
        Instant timestamp) {

    /**
     * Alias for entityId() to maintain backwards compatibility.
     * @deprecated Use entityId() instead
     */
    @Deprecated
    public UUID quoteId() {
        return entityId;
    }
}
