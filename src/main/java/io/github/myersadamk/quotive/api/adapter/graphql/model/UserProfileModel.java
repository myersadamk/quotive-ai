package io.github.myersadamk.quotive.api.adapter.graphql.model;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.domain.user.UserProfile;
import java.util.UUID;

/**
 * GraphQL response model for user profile.
 */
public record UserProfileModel(String id, String langPref, String createdAt) {

    public static UserProfileModel fromEntity(Entity<UUID, UserProfile> entity) {
        return new UserProfileModel(
                entity.id().toString(),
                entity.data().langPref(),
                entity.metadata().createdAt().toString());
    }
}
