package io.github.myersadamk.quotive.data.entity;

import io.github.myersadamk.quotive.domain.label.model.Label;

/**
 * Test builder for Label with sensible defaults.
 * Provides data fields only - database generates id.
 */
public final class LabelTestBuilder {
    private LabelTestBuilder() {}

    public static Label.Builder aLabel() {
        return Label.builder().key("test.label").displayName("Test Label").category("test");
    }

    public static Label.Builder aMoodLabel(String mood) {
        return Label.builder().key("mood." + mood).displayName(capitalize(mood)).category("mood");
    }

    public static Label.Builder aTopicLabel(String topic) {
        return Label.builder()
                .key("topic." + topic)
                .displayName(capitalize(topic))
                .category("topic");
    }

    public static Label.Builder aDomainLabel(String domain) {
        return Label.builder()
                .key("domain." + domain)
                .displayName(capitalize(domain))
                .category("domain");
    }

    public static Label.Builder aLabelContent() {
        return Label.builder().key("test.label").displayName("Test Label").category("test");
    }

    private static String capitalize(String str) {
        if (str == null || str.isEmpty()) {
            return str;
        }
        return str.substring(0, 1).toUpperCase() + str.substring(1);
    }
}
