package io.github.myersadamk.quotive.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration for quote import operations.
 *
 * @param chunkSize number of quotes to process in each batch during import
 */
@ConfigurationProperties(prefix = "quotive-ai.import")
public record ImportConfig(int chunkSize) {

    /**
     * Compact constructor with default value for chunk size.
     */
    public ImportConfig {
        if (chunkSize <= 0) {
            chunkSize = 1000;
        }
    }
}
