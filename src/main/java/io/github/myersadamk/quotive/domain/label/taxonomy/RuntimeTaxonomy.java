package io.github.myersadamk.quotive.domain.label.taxonomy;

import static net.logstash.logback.argument.StructuredArguments.keyValue;

import io.github.myersadamk.quotive.config.TaxonomyConfig;
import jakarta.annotation.PostConstruct;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;

/**
 * Runtime taxonomy combining static pillar metadata (YAML) with dynamic values (database).
 *
 * <p>The YAML config provides pillar display names and descriptions.
 * The database provides the current set of allowed values, which can grow
 * as the LLM suggests new values that pass guardrail validation.
 *
 * <p>Call {@link #refresh()} to reload values from the database, typically
 * once per labeling batch.
 */
@Slf4j
@Service
public class RuntimeTaxonomy {

    private final TaxonomyConfig seedConfig;
    private final DatabaseTaxonomyProvider dbProvider;
    private volatile Map<String, Set<String>> allowedValues = new ConcurrentHashMap<>();

    public RuntimeTaxonomy(TaxonomyConfig seedConfig, DatabaseTaxonomyProvider dbProvider) {
        this.seedConfig = seedConfig;
        this.dbProvider = dbProvider;
    }

    @PostConstruct
    public void init() {
        refresh();
    }

    /**
     * Reload allowed values from the database.
     *
     * <p>Call this at the start of each labeling batch to pick up
     * any new values added during previous batches.
     */
    public void refresh() {
        var newValues = dbProvider.loadAllowedValues();
        this.allowedValues = new ConcurrentHashMap<>(newValues);
        log.info(
                "Refreshed runtime taxonomy",
                keyValue("pillarCount", newValues.size()),
                keyValue(
                        "totalValues",
                        newValues.values().stream().mapToInt(Set::size).sum()));
    }

    /**
     * Check if a value is currently valid for a pillar.
     *
     * @param pillar the pillar name
     * @param value the value to check
     * @return true if the value is in the current allowed set
     */
    public boolean isValidValue(String pillar, String value) {
        Set<String> values = allowedValues.get(pillar);
        return values != null && values.contains(value);
    }

    /**
     * Get all currently allowed values for a pillar.
     *
     * @param pillar the pillar name
     * @return set of allowed values, or empty set if pillar unknown
     */
    public Set<String> getAllowedValues(String pillar) {
        return allowedValues.getOrDefault(pillar, Set.of());
    }

    /**
     * Get the display name for a pillar from the seed config.
     *
     * @param pillar the pillar name
     * @return display name, or null if pillar not in seed config
     */
    @Nullable
    public String getPillarDisplayName(String pillar) {
        TaxonomyConfig.PillarConfig config = seedConfig.getPillar(pillar);
        return config != null ? config.displayName() : null;
    }

    /**
     * Get the seed config for access to pillar metadata.
     *
     * @return the taxonomy seed configuration
     */
    public TaxonomyConfig getSeedConfig() {
        return seedConfig;
    }
}
