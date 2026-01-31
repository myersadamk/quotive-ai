package io.github.myersadamk.quotive.api.filter.auth;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.domain.user.UserProfile;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

/**
 * Request-scoped provider for the current authenticated user.
 *
 * <p>Set by {@code UserResolutionFilter} early in the request lifecycle.
 * Access via injection in controllers and services.
 *
 * <p>Usage:
 * <pre>
 * {@code
 * @RequiredArgsConstructor
 * @Service
 * public class CollectionService {
 *     private final CurrentUserProvider currentUserProvider;
 *
 *     public void createCollection(String name) {
 *         var userId = currentUserProvider.getCurrentUserId()
 *             .orElseThrow(() -> new UnauthorizedException("Authentication required"));
 *         // ...
 *     }
 * }
 * }
 * </pre>
 */
@Component
@RequestScope
public class CurrentUserProvider {

    private Entity<UUID, UserProfile> currentUser;

    /**
     * Get the current authenticated user.
     *
     * @return the user entity, or empty if not authenticated
     */
    public Optional<Entity<UUID, UserProfile>> getCurrentUser() {
        return Optional.ofNullable(currentUser);
    }

    /**
     * Get the current user's internal ID.
     *
     * @return the user UUID, or empty if not authenticated
     */
    public Optional<UUID> getCurrentUserId() {
        return getCurrentUser().map(Entity::id);
    }

    /**
     * Set the current user. Called by UserResolutionFilter.
     *
     * @param user the resolved user entity
     */
    public void setCurrentUser(Entity<UUID, UserProfile> user) {
        this.currentUser = user;
    }

    /**
     * Clear the current user. Called at end of request.
     */
    public void clear() {
        this.currentUser = null;
    }
}
