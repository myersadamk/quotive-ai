package io.github.myersadamk.quotive.data.entity;

import java.time.Instant;

/**
 * Generic wrapper combining domain data with database metadata.
 *
 * <p>Simple record - no Immutables needed, works with any data type.
 *
 * @param <D> Content type (e.g., Quote, Label)
 */
public record Entity<I, D>(I id, D data, EntityMetadata metadata) {

    /**
     * Convenience accessor for createdAt.
     */
    public Instant createdAt() {
        return metadata.createdAt();
    }

    /**
     * Convenience accessor for updatedAt.
     */
    public Instant updatedAt() {
        return metadata.updatedAt();
    }
}
