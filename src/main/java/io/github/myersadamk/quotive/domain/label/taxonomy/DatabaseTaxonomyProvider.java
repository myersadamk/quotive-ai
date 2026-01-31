package io.github.myersadamk.quotive.domain.label.taxonomy;

import static io.github.myersadamk.quotive.domain.data.jooq.tables.Label.LABEL;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.domain.data.jooq.tables.records.LabelRecord;
import io.github.myersadamk.quotive.domain.label.model.Label;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jooq.DSLContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Provides database-driven taxonomy operations.
 *
 * <p>Replaces YAML as the runtime source of truth for allowed values.
 * The label table is queried for current vocabulary; new values are
 * inserted via upsert to handle concurrent additions gracefully.
 */
@Service
public class DatabaseTaxonomyProvider {

    private final DSLContext dsl;

    public DatabaseTaxonomyProvider(DSLContext dsl) {
        this.dsl = dsl;
    }

    /**
     * Load all allowed values for each pillar from the label table.
     *
     * @return map of pillar name to set of allowed values
     */
    public Map<String, Set<String>> loadAllowedValues() {
        return dsl.selectFrom(LABEL).fetch().stream()
                .collect(Collectors.groupingBy(
                        LabelRecord::getCategory,
                        Collectors.mapping(record -> extractValue(record.getKey()), Collectors.toSet())));
    }

    /**
     * Add a new label value to the database.
     *
     * <p>Uses upsert to handle concurrent inserts gracefully - if the value
     * already exists, returns the existing label.
     *
     * @param pillar the pillar name (e.g., "mood")
     * @param value the value to add (e.g., "tranquil")
     * @param displayName the pillar's display name for the label record
     * @return the created or existing label entity
     */
    @Transactional
    public Entity<UUID, Label> addValue(String pillar, String value, String displayName) {
        String key = pillar + "." + value;

        // Try insert, on conflict do nothing
        var inserted = dsl.insertInto(LABEL)
                .set(LABEL.KEY, key)
                .set(LABEL.DISPLAY_NAME, displayName)
                .set(LABEL.CATEGORY, pillar)
                .onConflict(LABEL.KEY, LABEL.CATEGORY)
                .doNothing()
                .returning()
                .fetchOptional();

        if (inserted.isPresent()) {
            return toEntity(inserted.get());
        }

        // Already existed - fetch it
        return dsl.selectFrom(LABEL)
                .where(LABEL.KEY.eq(key).and(LABEL.CATEGORY.eq(pillar)))
                .fetchOptional(this::toEntity)
                .orElseThrow(() -> new IllegalStateException("Label should exist after upsert: " + key));
    }

    private String extractValue(String key) {
        int dot = key.indexOf('.');
        return dot >= 0 ? key.substring(dot + 1) : key;
    }

    private Entity<UUID, Label> toEntity(LabelRecord record) {
        var data = Label.builder()
                .key(record.getKey())
                .displayName(record.getDisplayName())
                .category(record.getCategory())
                .build();

        var metadata = new EntityMetadata(
                record.getCreatedAt().toInstant(), record.getUpdatedAt().toInstant(), record.getIsActive());

        return new Entity<>(record.getId(), data, metadata);
    }
}
