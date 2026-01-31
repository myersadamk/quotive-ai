package io.github.myersadamk.quotive.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "quotive-ai.features")
public record FeaturesConfig(boolean embeddingsEnabled, boolean authorEnrichmentEnabled) {}
