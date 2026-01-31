package io.github.myersadamk.quotive.domain.quote.model;

import java.util.Map;
import lombok.Builder;
import org.springframework.lang.Nullable;

/**
 * Author domain model - person who created a quote.
 *
 * <p>Contains biographical data without persistence concerns.
 * IDs and timestamps are managed by the Entity wrapper.
 *
 * <p>Author names are normalized (lowercase + trim) for deduplication
 * in the repository layer, but stored with original casing.
 */
@Builder
public record Author(
        String name,
        @Nullable String bio,
        @Nullable Integer birthYear,
        @Nullable Integer deathYear,
        Map<String, String> context) {

    /**
     * Compact constructor with defaults for optional fields.
     */
    public Author {
        if (context == null) {
            context = Map.of();
        }
    }
}
