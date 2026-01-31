package io.github.myersadamk.quotive.data.entity;

import io.github.myersadamk.quotive.domain.quote.model.QuoteAndLabelEdge;
import java.util.UUID;

/**
 * Test builder for QuoteAndLabelEdge (quote-to-label links with LLM provenance).
 * Provides fluent builders for creating label assessment test data.
 */
public final class QuoteAndLabelEdgeTestBuilder {
    private QuoteAndLabelEdgeTestBuilder() {}

    public static final String DEFAULT_MODEL_NAME = "ollama-llama3.1:8b";
    public static final String DEFAULT_MODEL_VERSION = "2024";
    public static final float DEFAULT_CONFIDENCE = 0.85f;

    public static QuoteAndLabelEdge.Builder aQuoteAndLabelAssessment(UUID quoteId, UUID labelId) {
        return QuoteAndLabelEdge.builder()
                .quoteId(quoteId)
                .labelId(labelId)
                .modelName(DEFAULT_MODEL_NAME)
                .modelVersion(DEFAULT_MODEL_VERSION)
                .confidence(DEFAULT_CONFIDENCE);
    }

    public static QuoteAndLabelEdge.Builder aQuoteAndLabelAssessmentWithRationale(
            UUID quoteId, UUID labelId, String rationale) {
        return QuoteAndLabelEdge.builder()
                .quoteId(quoteId)
                .labelId(labelId)
                .modelName(DEFAULT_MODEL_NAME)
                .modelVersion(DEFAULT_MODEL_VERSION)
                .confidence(DEFAULT_CONFIDENCE)
                .rationale(rationale);
    }
}
