package io.github.myersadamk.quotive.domain.label.model;

import io.github.myersadamk.quotive.domain.quote.model.QuoteAndLabelEdge;
import lombok.Builder;
import org.springframework.lang.Nullable;

/**
 * Label domain model - categorical metadata for quotes.
 *
 * <p>Labels are hierarchical with a category (e.g., "mood", "topic", "tone")
 * and a specific key within that category (e.g., "mood.calm").
 *
 * <p>When associated with a quote via {@link QuoteAndLabelEdge}, additional
 * provenance metadata (confidence, rationale) is tracked at the relationship level.
 */
@Builder
public record Label(
        String key, String displayName, String category, @Nullable Float confidence, @Nullable String rationale) {}
