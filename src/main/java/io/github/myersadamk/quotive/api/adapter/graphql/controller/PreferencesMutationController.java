package io.github.myersadamk.quotive.api.adapter.graphql.controller;

import static net.logstash.logback.argument.StructuredArguments.kv;

import io.github.myersadamk.quotive.api.adapter.graphql.model.PreferencesInput;
import io.github.myersadamk.quotive.api.adapter.graphql.model.UserProfileModel;
import io.github.myersadamk.quotive.api.filter.auth.CurrentUserProvider;
import io.github.myersadamk.quotive.data.repository.UserRepository;
import io.github.myersadamk.quotive.domain.user.UserProfile;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;

/**
 * GraphQL controller for user preference mutations.
 *
 * <p>All mutations require authentication. User can only modify their own preferences.
 */
@Slf4j
@RequiredArgsConstructor
@Controller
public class PreferencesMutationController {

    private final CurrentUserProvider currentUserProvider;
    private final UserRepository userRepository;

    /**
     * Update current user's preferences.
     *
     * @param input typed input containing preference fields to update
     * @return the updated user profile
     */
    @MutationMapping
    @PreAuthorize("isAuthenticated()")
    public UserProfileModel updatePreferences(@Argument PreferencesInput input) {
        var user = currentUserProvider
                .getCurrentUser()
                .orElseThrow(() -> new AccessDeniedException("Authentication required"));

        // Merge input with existing profile
        var currentProfile = user.data();
        var newLangPref = input.langPref() != null ? input.langPref() : currentProfile.langPref();

        var updatedProfile = UserProfile.builder()
                .externalRef(currentProfile.externalRef())
                .langPref(newLangPref)
                .build();

        log.info("Updating preferences {} {}", kv("userId", user.id()), kv("langPref", newLangPref));

        var updated = userRepository
                .update(user.id(), updatedProfile)
                .orElseThrow(() -> new IllegalStateException("User not found after authentication"));

        return UserProfileModel.fromEntity(updated);
    }
}
