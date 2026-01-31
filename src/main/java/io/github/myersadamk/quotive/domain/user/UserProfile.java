package io.github.myersadamk.quotive.domain.user;

import lombok.Builder;
import org.springframework.lang.Nullable;

/**
 * User profile domain model - user preferences and identity.
 *
 * <p>Minimal user profile supporting personalization features.
 * ID and timestamps are managed by the Entity wrapper.
 */
@Builder
public record UserProfile(@Nullable String externalRef, String langPref) {

    /**
     * Compact constructor with defaults for optional fields.
     */
    public UserProfile {
        if (langPref == null) {
            langPref = "en";
        }
    }
}
