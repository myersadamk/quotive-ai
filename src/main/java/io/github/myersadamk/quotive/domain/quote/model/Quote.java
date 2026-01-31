package io.github.myersadamk.quotive.domain.quote.model;

import java.util.Map;
import lombok.Builder;
import org.springframework.lang.Nullable;

/**
 * Quote domain model - semantic content and attribution.
 *
 * <p>Contains the business data for a quote without any persistence concerns.
 * IDs and timestamps are managed by the Entity wrapper.
 */
@Builder
public record Quote(
        String text,
        String authorName,
        @Nullable String sourceTitle,
        @Nullable Integer sourceYear,
        String lang,
        Map<String, String> context) {

    /**
     * Compact constructor with defaults for optional fields.
     */
    public Quote {
        if (lang == null) {
            lang = "en";
        }
        if (context == null) {
            context = Map.of();
        }
    }
}
