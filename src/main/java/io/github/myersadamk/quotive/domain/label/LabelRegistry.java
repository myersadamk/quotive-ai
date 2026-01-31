package io.github.myersadamk.quotive.domain.label;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.myersadamk.quotive.config.CacheConfig;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.repository.LabelAssessmentRepository;
import io.github.myersadamk.quotive.data.repository.LabelRepository;
import io.github.myersadamk.quotive.domain.label.model.Label;
import io.github.myersadamk.quotive.domain.quote.model.QuoteAndLabelEdge;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service for managing label catalog and label-to-quote assignments.
 * Focuses purely on label operations - quote ingestion is separate.
 *
 * <p>Responsibilities:
 * <ul>
 *   <li>Ensure labels exist in catalog (upsert)</li>
 *   <li>Assign labels to quotes with provenance metadata</li>
 *   <li>Cache label lookups for performance</li>
 * </ul>
 */
@Service
public class LabelRegistry {

    private final LabelRepository labelRepository;
    private final LabelAssessmentRepository labelAssessmentRepository;
    private final Cache<String, UUID> labelIdCache;

    public LabelRegistry(
            LabelRepository labelRepository,
            LabelAssessmentRepository labelAssessmentRepository,
            CacheConfig cacheConfig) {
        this.labelRepository = labelRepository;
        this.labelAssessmentRepository = labelAssessmentRepository;
        this.labelIdCache = Caffeine.newBuilder()
                .expireAfterWrite(cacheConfig.labelTtlMinutes(), TimeUnit.MINUTES)
                .maximumSize(10_000)
                .build();
    }

    /**
     * Ensure a label exists in the catalog, creating it if needed.
     * Uses Caffeine cache to avoid repeated database lookups.
     *
     * @param labelKey key in format "category.value" (e.g., "mood.calm")
     * @return UUID of the label
     */
    public UUID registerLabel(String labelKey) {
        return labelIdCache.get(labelKey, this::loadOrCreateLabel);
    }

    @Transactional
    protected UUID loadOrCreateLabel(String labelKey) {
        // Parse category and value from key
        String[] parts = labelKey.split("\\.", 2);
        if (parts.length != 2) {
            throw new IllegalArgumentException("Invalid label key format: " + labelKey + " (expected: category.value)");
        }

        String category = parts[0];
        String value = parts[1];

        // Create display name from value (capitalize first letter, replace dashes with spaces)
        String displayName =
                value.substring(0, 1).toUpperCase() + value.substring(1).replace("-", " ");

        // Upsert label
        Label labelContent = Label.builder()
                .key(labelKey)
                .displayName(displayName)
                .category(category)
                .build();

        Entity<UUID, Label> label = labelRepository.save(labelContent);

        return label.id();
    }

    /**
     * Assign labels to quotes with full provenance metadata.
     * Each assessment includes model info, confidence, and rationale.
     *
     * @param assessments label assignments to persist
     */
    @Transactional
    public void persistEdge(List<QuoteAndLabelEdge> assessments) {
        for (QuoteAndLabelEdge assessment : assessments) {
            labelAssessmentRepository.save(assessment);
        }
    }
}
