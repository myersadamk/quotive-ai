package io.github.myersadamk.quotive.data.query;

import static io.github.myersadamk.quotive.data.entity.QuoteEmbeddingTestBuilder.DEFAULT_DIM;
import static io.github.myersadamk.quotive.data.entity.QuoteEmbeddingTestBuilder.DEFAULT_MODEL;
import static io.github.myersadamk.quotive.data.entity.QuoteEmbeddingTestBuilder.DEFAULT_VERSION;
import static io.github.myersadamk.quotive.data.entity.QuoteEmbeddingTestBuilder.randomVector;

import io.github.myersadamk.quotive.domain.quote.QuoteSimilarityService;

/**
 * Test builder for FindEmbeddingsQuery (semantic search queries).
 * Provides fluent builders for embedding search operations.
 * Uses DEFAULT_MODEL and DEFAULT_VERSION from QuoteEmbeddingTestBuilder for consistency.
 */
public final class EmbeddingSearchQueryTestBuilder {
    private EmbeddingSearchQueryTestBuilder() {}

    public static final int DEFAULT_LIMIT = 10;

    public static QuoteSimilarityService.FindEmbeddingsQuery.Builder aSearchQuery() {
        return QuoteSimilarityService.FindEmbeddingsQuery.builder()
                .queryVector(randomVector(DEFAULT_DIM))
                .modelName(DEFAULT_MODEL)
                .modelVersion(DEFAULT_VERSION)
                .limit(DEFAULT_LIMIT);
    }

    public static QuoteSimilarityService.FindEmbeddingsQuery.Builder aSearchQueryWithModel(
            String modelName, String modelVersion) {
        return QuoteSimilarityService.FindEmbeddingsQuery.builder()
                .queryVector(randomVector(DEFAULT_DIM))
                .modelName(modelName)
                .modelVersion(modelVersion)
                .limit(DEFAULT_LIMIT);
    }
}
