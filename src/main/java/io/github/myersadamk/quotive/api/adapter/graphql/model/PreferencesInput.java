package io.github.myersadamk.quotive.api.adapter.graphql.model;

import org.springframework.lang.Nullable;

/**
 * GraphQL input type for updating user preferences.
 *
 * @param langPref the user's preferred language, or null to preserve existing value
 */
public record PreferencesInput(@Nullable String langPref) {}
