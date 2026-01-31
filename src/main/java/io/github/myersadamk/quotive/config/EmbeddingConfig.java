package io.github.myersadamk.quotive.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "quotive-ai.embedding")
@Validated
public record EmbeddingConfig(
        @NotBlank String modelName,
        @NotBlank String modelVersion,
        @Min(1) @Max(4096) int dimensions,
        @Min(1) @Max(100) int batchSize,
        @Min(1) @Max(300) int timeoutSeconds,
        @Min(1000) long jobIntervalMs) {}
