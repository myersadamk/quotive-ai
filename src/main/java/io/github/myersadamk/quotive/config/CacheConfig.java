package io.github.myersadamk.quotive.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "quotive-ai.cache")
public record CacheConfig(int labelTtlMinutes) {
    public CacheConfig {
        if (labelTtlMinutes <= 0) labelTtlMinutes = 60;
    }
}
