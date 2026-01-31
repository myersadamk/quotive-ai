package io.github.myersadamk.quotive.data.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Test builder for label embeddings with vector utilities.
 * Provides helper methods for generating test embeddings.
 *
 * <p>Uses 1024-dimensional vectors (mxbai-embed-large model).
 */
public final class LabelEmbeddingTestBuilder {
    private LabelEmbeddingTestBuilder() {}

    public static final String DEFAULT_MODEL = "mxbai-embed-large";
    public static final int DEFAULT_DIM = 1024;

    /**
     * Generate a deterministic vector for reproducible tests.
     * Vector values are based on seed to ensure consistent similarity calculations.
     *
     * @param seed seed for deterministic generation
     * @return deterministic normalized 1024-dim vector as float[]
     */
    public static float[] deterministicVector(int seed) {
        return deterministicVector(DEFAULT_DIM, seed);
    }

    /**
     * Generate a deterministic vector with specified dimension.
     *
     * @param dim vector dimension
     * @param seed seed for deterministic generation
     * @return deterministic normalized vector as float[]
     */
    public static float[] deterministicVector(int dim, int seed) {
        Random rand = new Random(seed);
        float[] vector = new float[dim];
        double sumSquares = 0.0;

        // Generate values
        for (int i = 0; i < dim; i++) {
            float val = (rand.nextFloat() - 0.5f) * 2; // Range [-1, 1]
            vector[i] = val;
            sumSquares += val * val;
        }

        // Normalize to unit length for cosine similarity
        float magnitude = (float) Math.sqrt(sumSquares);
        for (int i = 0; i < dim; i++) {
            vector[i] = vector[i] / magnitude;
        }

        return vector;
    }

    /**
     * Generate a random vector for test data.
     * Normalized to unit length for proper cosine similarity.
     *
     * @return random normalized 1024-dim vector as float[]
     */
    public static float[] randomVector() {
        return deterministicVector(DEFAULT_DIM, new Random().nextInt());
    }

    /**
     * Generate two vectors with a target cosine similarity using Gram-Schmidt orthogonalization.
     * Creates a mathematically precise similarity relationship.
     *
     * @param baseSeed seed for the base vector
     * @param targetSimilarity target cosine similarity (0.0 to 1.0)
     * @return pair of normalized vectors with the target similarity
     */
    public static float[][] similarVectorPair(int baseSeed, double targetSimilarity) {
        float[] base = deterministicVector(baseSeed);

        // Generate a random vector to create the orthogonal component
        float[] random = deterministicVector(baseSeed + 1000);

        // Gram-Schmidt: create a vector orthogonal to base
        // perpendicular = random - (random · base) * base
        double dotProduct = 0.0;
        for (int i = 0; i < DEFAULT_DIM; i++) {
            dotProduct += random[i] * base[i];
        }

        float[] perpendicular = new float[DEFAULT_DIM];
        double perpSumSquares = 0.0;
        for (int i = 0; i < DEFAULT_DIM; i++) {
            perpendicular[i] = (float) (random[i] - dotProduct * base[i]);
            perpSumSquares += perpendicular[i] * perpendicular[i];
        }

        // Normalize perpendicular
        float perpMagnitude = (float) Math.sqrt(perpSumSquares);
        for (int i = 0; i < DEFAULT_DIM; i++) {
            perpendicular[i] = perpendicular[i] / perpMagnitude;
        }

        // Create similar vector: cos(θ)*base + sin(θ)*perpendicular
        // where θ = acos(targetSimilarity)
        double theta = Math.acos(targetSimilarity);
        double cosTheta = Math.cos(theta);
        double sinTheta = Math.sin(theta);

        float[] similar = new float[DEFAULT_DIM];
        for (int i = 0; i < DEFAULT_DIM; i++) {
            similar[i] = (float) (cosTheta * base[i] + sinTheta * perpendicular[i]);
        }

        return new float[][] {base, similar};
    }

    /**
     * Convert float[] to List<Float> for compatibility with other test builders.
     */
    public static List<Float> toList(float[] array) {
        List<Float> list = new ArrayList<>(array.length);
        for (float v : array) {
            list.add(v);
        }
        return list;
    }
}
