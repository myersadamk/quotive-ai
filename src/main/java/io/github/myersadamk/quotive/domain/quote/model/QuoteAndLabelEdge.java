package io.github.myersadamk.quotive.domain.quote.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.lang.Nullable;

/**
 * Relationship between a quote and a label, with AI provenance metadata.
 *
 * <p>Captures the many-to-many relationship between quotes and labels,
 * along with the model that made the association and its confidence level.
 */
@Builder
public record QuoteAndLabelEdge(
        UUID quoteId,
        UUID labelId,
        String modelName,
        String modelVersion,
        Float confidence,
        @Nullable String rationale) {}
