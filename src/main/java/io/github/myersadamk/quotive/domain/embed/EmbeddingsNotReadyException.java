package io.github.myersadamk.quotive.domain.embed;

/**
 * Thrown when semantic search is attempted before embeddings have been generated.
 * This is a transient condition that resolves once the embedding background job runs.
 */
public class EmbeddingsNotReadyException extends RuntimeException {

    public EmbeddingsNotReadyException() {
        super("Search is temporarily unavailable while embeddings are being generated. Please try again later.");
    }
}
