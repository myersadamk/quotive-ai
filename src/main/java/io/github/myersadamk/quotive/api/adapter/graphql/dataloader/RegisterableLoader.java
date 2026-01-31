package io.github.myersadamk.quotive.api.adapter.graphql.dataloader;

import java.util.Map;
import java.util.Set;
import org.dataloader.BatchLoaderEnvironment;
import org.reactivestreams.Publisher;
import org.springframework.graphql.execution.BatchLoaderRegistry;

/**
 * GraphQL-specific batch loader abstraction for registering reactive DataLoader batch functions.
 *
 * @param <K> key type
 * @param <V> value type
 */
public interface RegisterableLoader<K, V> {

    Publisher<Map<K, V>> load(Set<K> keys, BatchLoaderEnvironment env);

    /**
     * Register this loader with the registry using its concrete key/value types.
     * Implementations must call registry.forTypePair(...).withName(...) as needed.
     */
    void register(BatchLoaderRegistry registry);
}
