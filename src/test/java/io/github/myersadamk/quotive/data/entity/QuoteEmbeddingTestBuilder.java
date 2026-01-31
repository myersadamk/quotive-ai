package io.github.myersadamk.quotive.data.entity;

import io.github.myersadamk.quotive.domain.quote.model.QuoteEmbedding;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Test builder for QuoteEmbedding with vector utilities.
 * Provides fluent builders and helper methods for generating test embeddings.
 *
 * <p>Uses 1024-dimensional vectors (mxbai-embed-large model).
 */
public final class QuoteEmbeddingTestBuilder {
    private QuoteEmbeddingTestBuilder() {}

    public static final String DEFAULT_MODEL = "mxbai-embed-large";
    public static final String DEFAULT_VERSION = "v1";
    public static final int DEFAULT_DIM = 1024;

    public static QuoteEmbedding.Builder anEmbedding(UUID quoteId) {
        return QuoteEmbedding.builder()
                .quoteId(quoteId)
                .modelName(DEFAULT_MODEL)
                .modelVersion(DEFAULT_VERSION)
                .dim(DEFAULT_DIM)
                .embedding(randomVector(DEFAULT_DIM));
    }

    public static QuoteEmbedding.Builder anEmbeddingWithModel(UUID quoteId, String modelName, String modelVersion) {
        return QuoteEmbedding.builder()
                .quoteId(quoteId)
                .modelName(modelName)
                .modelVersion(modelVersion)
                .dim(DEFAULT_DIM)
                .embedding(randomVector(DEFAULT_DIM));
    }

    /**
     * Generate a deterministic vector for reproducible tests.
     * Vector values are based on seed to ensure consistent similarity calculations.
     *
     * @param dim vector dimension
     * @param seed seed for deterministic generation
     * @return deterministic normalized vector
     */
    public static List<Float> deterministicVector(int dim, int seed) {
        Random rand = new Random(seed);
        List<Float> vector = new ArrayList<>(dim);
        double sumSquares = 0.0;

        // Generate values
        for (int i = 0; i < dim; i++) {
            float val = (rand.nextFloat() - 0.5f) * 2; // Range [-1, 1]
            vector.add(val);
            sumSquares += val * val;
        }

        // Normalize to unit length for cosine similarity
        float magnitude = (float) Math.sqrt(sumSquares);
        for (int i = 0; i < dim; i++) {
            vector.set(i, vector.get(i) / magnitude);
        }

        return vector;
    }

    /**
     * Generate a random vector for test data.
     * Normalized to unit length for proper cosine similarity.
     *
     * @param dim vector dimension
     * @return random normalized vector
     */
    public static List<Float> randomVector(int dim) {
        return deterministicVector(dim, new Random().nextInt());
    }
}
