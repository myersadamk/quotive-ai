package io.github.myersadamk.quotive.domain.label;

import static net.logstash.logback.argument.StructuredArguments.kv;

import io.github.myersadamk.quotive.config.TaxonomyConfig;
import io.github.myersadamk.quotive.data.repository.LabelRepository;
import io.github.myersadamk.quotive.domain.label.model.Label;
import io.github.myersadamk.quotive.domain.label.taxonomy.RuntimeTaxonomy;
import jakarta.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seeds labels from the taxonomy configuration into the database at startup.
 *
 * <p>Responsibilities:
 * <ul>
 *   <li>Compare taxonomy YAML to database labels</li>
 *   <li>Insert missing labels automatically (idempotent upsert)</li>
 *   <li>Log the diff for visibility</li>
 *   <li>Run after Flyway migrations complete</li>
 * </ul>
 *
 * <p>This component ensures the label catalog stays in sync with the taxonomy
 * without requiring manual SQL migrations for each new value.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LabelSeeder {

    private final TaxonomyConfig taxonomyConfig;
    private final LabelRepository labelRepository;
    private final RuntimeTaxonomy runtimeTaxonomy;

    @PostConstruct
    @Transactional
    public void seedLabels() {
        log.info(
                "Starting label seeding from taxonomy",
                kv("taxonomyVersion", taxonomyConfig.version()),
                kv("pillarCount", taxonomyConfig.pillarCount()));

        long existingCount = labelRepository.count();
        List<String> seededLabels = new ArrayList<>();
        List<String> existingLabels = new ArrayList<>();

        for (Map.Entry<String, TaxonomyConfig.PillarConfig> pillarEntry :
                taxonomyConfig.pillars().entrySet()) {
            String pillarName = pillarEntry.getKey();
            TaxonomyConfig.PillarConfig pillar = pillarEntry.getValue();

            for (String value : pillar.values()) {
                String labelKey = pillarName + "." + value;
                String displayName = capitalizeDisplayName(value);

                // Check if label already exists
                var existingLabel = labelRepository.findByKeyAndCategory(labelKey, pillarName);

                if (existingLabel.isEmpty()) {
                    // Insert new label
                    Label label = Label.builder()
                            .key(labelKey)
                            .displayName(displayName)
                            .category(pillarName)
                            .build();

                    labelRepository.save(label);
                    seededLabels.add(labelKey);

                    log.debug("Seeded new label", kv("key", labelKey), kv("pillar", pillarName));
                } else {
                    existingLabels.add(labelKey);
                }
            }
        }

        long newCount = labelRepository.count();

        if (seededLabels.isEmpty()) {
            log.info(
                    "Label seeding complete - no new labels",
                    kv("existingLabels", existingCount),
                    kv("taxonomyVersion", taxonomyConfig.version()));
        } else {
            log.info(
                    "Label seeding complete",
                    kv("seededCount", seededLabels.size()),
                    kv("existingCount", existingLabels.size()),
                    kv("totalLabels", newCount),
                    kv("taxonomyVersion", taxonomyConfig.version()));

            if (log.isDebugEnabled()) {
                log.debug("Seeded labels: {}", seededLabels);
            }
        }

        // Refresh RuntimeTaxonomy to pick up seeded values
        runtimeTaxonomy.refresh();
    }

    /**
     * Capitalize the first letter of a value for display.
     * Converts "matteroffact" to "Matteroffact", "calm" to "Calm".
     */
    private String capitalizeDisplayName(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }
}
