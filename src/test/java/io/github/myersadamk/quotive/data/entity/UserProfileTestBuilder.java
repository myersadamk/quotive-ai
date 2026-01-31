package io.github.myersadamk.quotive.data.entity;

import io.github.myersadamk.quotive.domain.user.UserProfile;

/**
 * Test builder for UserProfile domain data.
 */
public final class UserProfileTestBuilder {
    private UserProfileTestBuilder() {}

    public static UserProfile.Builder aUserProfile() {
        return UserProfile.builder().externalRef("test-user-123").langPref("en");
    }

    public static UserProfile.Builder aUserProfileWithSpanish() {
        return UserProfile.builder().externalRef("test-user-es").langPref("es");
    }

    public static UserProfile.Builder aUserProfileWithoutExternalRef() {
        return UserProfile.builder().externalRef(null).langPref("en");
    }
}
