package io.github.myersadamk.quotive.api.filter.auth;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.domain.user.UserProfile;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("CurrentUserProvider")
class CurrentUserProviderTest {

    @Test
    @DisplayName("should return empty when no user set")
    void shouldReturnEmptyWhenNoUserSet() {
        var provider = new CurrentUserProvider();
        assertThat(provider.getCurrentUser()).isEmpty();
    }

    @Test
    @DisplayName("should return user after setting")
    void shouldReturnUserAfterSetting() {
        var provider = new CurrentUserProvider();
        var user = createTestUser();

        provider.setCurrentUser(user);

        assertThat(provider.getCurrentUser()).contains(user);
        assertThat(provider.getCurrentUserId()).contains(user.id());
    }

    @Test
    @DisplayName("should clear user")
    void shouldClearUser() {
        var provider = new CurrentUserProvider();
        provider.setCurrentUser(createTestUser());

        provider.clear();

        assertThat(provider.getCurrentUser()).isEmpty();
    }

    private Entity<UUID, UserProfile> createTestUser() {
        var profile =
                UserProfile.builder().externalRef("auth0|test").langPref("en").build();
        var metadata = new EntityMetadata(Instant.now(), Instant.now(), true);
        return new Entity<>(UUID.randomUUID(), profile, metadata);
    }
}
