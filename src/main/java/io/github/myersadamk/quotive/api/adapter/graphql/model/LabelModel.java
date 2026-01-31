package io.github.myersadamk.quotive.api.adapter.graphql.model;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.domain.label.model.Label;
import java.util.UUID;
import org.springframework.lang.Nullable;

/**
 * GraphQL response wrapper for Label.
 * Wraps Entity&lt;UUID, Label&gt; and exposes all domain fields.
 *
 * <p>Unlike the previous version, this now exposes confidence and rationale
 * to provide clients with AI labeling provenance information.
 *
 * @param id unique identifier as String
 * @param key label key in format "category.value" (e.g., "mood.calm")
 * @param displayName human-readable display name
 * @param category label category (e.g., "mood", "topic", "tone")
 * @param confidence AI confidence score [0.0, 1.0], null if not AI-assigned
 * @param rationale LLM explanation for assignment, null if not AI-assigned
 */
public record LabelModel(
        String id,
        String key,
        String displayName,
        String category,
        @Nullable Float confidence,
        @Nullable String rationale) {

    /**
     * Create from domain Entity.
     * Preserves all domain fields including AI provenance.
     */
    public static LabelModel fromEntity(Entity<UUID, Label> entity) {
        Label label = entity.data();
        return new LabelModel(
                entity.id().toString(),
                label.key(),
                label.displayName(),
                label.category(),
                label.confidence(),
                label.rationale());
    }
}
