package io.github.myersadamk.quotive.data.entity;

import java.time.Instant;
import lombok.Builder;
import org.springframework.lang.Nullable;

/**
 * Common metadata for persisted entities.
 */
@Builder
public record EntityMetadata(@Nullable Instant createdAt, @Nullable Instant updatedAt, Boolean isActive) {

    /**
     * Compact constructor with defaults for optional fields.
     */
    public EntityMetadata {
        if (isActive == null) {
            isActive = true;
        }
    }
}
