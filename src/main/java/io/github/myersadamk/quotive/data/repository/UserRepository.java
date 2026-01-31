package io.github.myersadamk.quotive.data.repository;

import static io.github.myersadamk.quotive.domain.data.jooq.tables.UserProfile.USER_PROFILE;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.domain.data.jooq.tables.records.UserProfileRecord;
import io.github.myersadamk.quotive.domain.user.UserProfile;
import java.util.Optional;
import java.util.UUID;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

/**
 * JOOQ implementation of UserProfileRepository using DSLContext for type-safe SQL.
 */
@Repository
public class UserRepository {
    private final DSLContext dsl;

    public UserRepository(DSLContext dsl) {
        this.dsl = dsl;
    }

    public Optional<Entity<UUID, UserProfile>> findById(UUID id) {
        return dsl.selectFrom(USER_PROFILE).where(USER_PROFILE.ID.eq(id)).fetchOptional(this::toEntity);
    }

    /**
     * Find user by external reference (e.g., Auth0 user ID).
     *
     * @param externalRef the external identity provider reference
     * @return the user profile if found
     */
    public Optional<Entity<UUID, UserProfile>> findByExternalRef(String externalRef) {
        if (externalRef == null) {
            return Optional.empty();
        }
        return dsl.selectFrom(USER_PROFILE)
                .where(USER_PROFILE.EXTERNAL_REF.eq(externalRef))
                .fetchOptional(this::toEntity);
    }

    /**
     * Insert a new user profile.
     * Database generates id and timestamps.
     *
     * @param userProfile domain data
     * @return complete Entity with database-generated metadata
     */
    public Entity<UUID, UserProfile> save(UserProfile userProfile) {
        var record = dsl.insertInto(USER_PROFILE)
                .set(USER_PROFILE.EXTERNAL_REF, userProfile.externalRef())
                .set(USER_PROFILE.LANG_PREF, userProfile.langPref())
                .returning()
                .fetchOne();

        return toEntity(record);
    }

    /**
     * Insert a new user profile, handling concurrent inserts gracefully.
     *
     * <p>Uses ON CONFLICT DO NOTHING to handle race conditions where multiple
     * concurrent requests try to create the same user. If the insert is skipped
     * due to conflict, re-fetches the existing user.
     *
     * @param userProfile domain data
     * @return the created or existing Entity
     */
    public Entity<UUID, UserProfile> saveIfAbsent(UserProfile userProfile) {
        var record = dsl.insertInto(USER_PROFILE)
                .set(USER_PROFILE.EXTERNAL_REF, userProfile.externalRef())
                .set(USER_PROFILE.LANG_PREF, userProfile.langPref())
                .onConflict(USER_PROFILE.EXTERNAL_REF)
                .doNothing()
                .returning()
                .fetchOne();

        // If conflict occurred, returning() returns null - fetch existing
        if (record == null) {
            return findByExternalRef(userProfile.externalRef())
                    .orElseThrow(() -> new IllegalStateException(
                            "User should exist after conflict: " + userProfile.externalRef()));
        }

        return toEntity(record);
    }

    /**
     * Update an existing user profile.
     *
     * @param id the user ID
     * @param userProfile the updated profile data
     * @return the updated entity, or empty if user not found
     */
    public Optional<Entity<UUID, UserProfile>> update(UUID id, UserProfile userProfile) {
        return dsl.update(USER_PROFILE)
                .set(USER_PROFILE.LANG_PREF, userProfile.langPref())
                .where(USER_PROFILE.ID.eq(id))
                .returning()
                .fetchOptional(this::toEntity);
    }

    /**
     * Count total user profiles.
     *
     * @return number of users in database
     */
    public long count() {
        return dsl.selectCount().from(USER_PROFILE).fetchOne(0, long.class);
    }

    /**
     * Delete all user profiles - for test cleanup only.
     */
    public void deleteAll() {
        dsl.deleteFrom(USER_PROFILE).execute();
    }

    private Entity<UUID, UserProfile> toEntity(UserProfileRecord record) {
        var data = UserProfile.builder()
                .externalRef(record.getExternalRef())
                .langPref(record.getLangPref())
                .build();

        var metadata = new EntityMetadata(
                record.getCreatedAt().toInstant(), record.getUpdatedAt().toInstant(), true);

        return new Entity<>(record.getId(), data, metadata);
    }
}
