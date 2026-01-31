package io.github.myersadamk.quotive.config;

import static net.logstash.logback.argument.StructuredArguments.kv;

import jakarta.annotation.PostConstruct;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Validates the taxonomy configuration at startup.
 *
 * <p>Ensures all pillars have an "unknown" fallback value and at least one value defined.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TaxonomyValidator {

    private final TaxonomyConfig taxonomyConfig;

    @PostConstruct
    void validate() {
        log.info(
                "Validating taxonomy configuration",
                kv("version", taxonomyConfig.version()),
                kv("pillarCount", taxonomyConfig.pillarCount()));

        for (Map.Entry<String, TaxonomyConfig.PillarConfig> entry :
                taxonomyConfig.pillars().entrySet()) {
            String pillarName = entry.getKey();
            TaxonomyConfig.PillarConfig pillar = entry.getValue();

            if (pillar.values() == null || pillar.values().isEmpty()) {
                throw new IllegalStateException("Pillar '" + pillarName + "' must have at least one value");
            }

            if (!pillar.hasUnknownFallback()) {
                throw new IllegalStateException("Pillar '" + pillarName + "' must have 'unknown' as a fallback value");
            }

            log.debug(
                    "Validated pillar",
                    kv("pillar", pillarName),
                    kv("valueCount", pillar.values().size()));
        }

        log.info(
                "Taxonomy validated successfully",
                kv("version", taxonomyConfig.version()),
                kv("totalValues", countTotalValues()));
    }

    private int countTotalValues() {
        return taxonomyConfig.pillars().values().stream()
                .mapToInt(pillar -> pillar.values().size())
                .sum();
    }
}
