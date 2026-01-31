package io.github.myersadamk.quotive.domain.user;

import java.time.Instant;
import java.util.UUID;
import lombok.Builder;
import org.springframework.lang.Nullable;

/**
 * User feedback on a quote.
 *
 * <p>Composite key: (userId, quoteId, event)
 */
@Builder
public record UserFeedback(UUID userId, UUID quoteId, String event, float strength, @Nullable Instant createdAt) {

    public UserFeedback {
        if (strength == 0) {
            strength = 1.0f;
        }
    }
}
