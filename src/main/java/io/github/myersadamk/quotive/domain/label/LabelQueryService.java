package io.github.myersadamk.quotive.domain.label;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.repository.LabelRepository;
import io.github.myersadamk.quotive.domain.label.model.Label;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Query service for labels.
 * Provides query APIs for controllers and DataLoaders.
 */
@RequiredArgsConstructor
@Service
public class LabelQueryService {

    private final LabelRepository labelRepository;

    /**
     * Get all labels across all categories.
     *
     * @return list of all label entities
     */
    public List<Entity<UUID, Label>> findAll() {
        return labelRepository.findAll();
    }

    /**
     * Get labels filtered by category.
     *
     * @param category label category (e.g., "mood", "topic", "tone")
     * @return list of label entities in the specified category
     */
    public List<Entity<UUID, Label>> findByCategory(String category) {
        return labelRepository.findByCategory(category);
    }

    /**
     * Batch load labels by their IDs.
     * Used by GraphQL DataLoader for efficient N+1 query resolution.
     *
     * @param ids list of label UUIDs
     * @return list of label entities in the same order as input IDs (null for missing labels)
     */
    public List<Entity<UUID, Label>> findByIds(List<UUID> ids) {
        return labelRepository.findByIds(ids);
    }
}
