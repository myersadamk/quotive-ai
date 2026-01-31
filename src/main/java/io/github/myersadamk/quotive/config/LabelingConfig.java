package io.github.myersadamk.quotive.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "quotive-ai.labeling")
@Validated
public record LabelingConfig(
        @NotBlank String modelName,
        @NotBlank String modelVersion,
        @Min(1) @Max(100) int batchSize,
        @Min(1) @Max(300) int timeoutSeconds,
        boolean enabled,
        @Min(1) long jobIntervalMs,
        @Min(1) @Max(16) int concurrency,
        List<String> pillars) {

    public LabelingConfig {
        if (pillars == null) pillars = List.of();
    }

    /**
     * Get pillars to run, or all pillars if empty.
     */
    public List<String> pillarsOrAll(List<String> allPillars) {
        return pillars.isEmpty() ? allPillars : pillars;
    }
}
