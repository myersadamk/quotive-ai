package io.github.myersadamk.quotive.domain.embed;

import java.util.UUID;

/**
 * Thrown when a quote does not have an embedding generated yet.
 */
public class EmbeddingNotFoundException extends RuntimeException {
    private final UUID quoteId;

    public EmbeddingNotFoundException(UUID quoteId) {
        super("No embedding found for quote: " + quoteId);
        this.quoteId = quoteId;
    }

    public UUID getQuoteId() {
        return quoteId;
    }
}
