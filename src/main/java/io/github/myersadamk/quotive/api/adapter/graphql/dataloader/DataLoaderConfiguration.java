package io.github.myersadamk.quotive.api.adapter.graphql.dataloader;

import jakarta.annotation.PostConstruct;
import java.util.List;
import org.springframework.context.annotation.Configuration;
import org.springframework.graphql.execution.BatchLoaderRegistry;

/**
 * Centralized configuration for GraphQL DataLoaders.
 *
 * Registers loaders after bean construction via {@link PostConstruct} to clearly separate
 * dependency injection from registry population.
 */
@Configuration
public class DataLoaderConfiguration {

    private final BatchLoaderRegistry registry;
    private final List<RegisterableLoader<?, ?>> loaders;

    public DataLoaderConfiguration(BatchLoaderRegistry registry, List<RegisterableLoader<?, ?>> loaders) {
        this.registry = registry;
        this.loaders = loaders;
    }

    @PostConstruct
    void registerAll() {
        loaders.forEach(loader -> loader.register(registry));
    }
}
