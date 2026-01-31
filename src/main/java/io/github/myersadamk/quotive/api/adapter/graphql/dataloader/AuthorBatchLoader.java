package io.github.myersadamk.quotive.api.adapter.graphql.dataloader;

import static net.logstash.logback.argument.StructuredArguments.kv;

import io.github.myersadamk.quotive.api.adapter.graphql.model.AuthorModel;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.repository.AuthorRepository;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dataloader.BatchLoaderEnvironment;
import org.reactivestreams.Publisher;
import org.springframework.graphql.execution.BatchLoaderRegistry;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Batch loader for Author entities (UUID → AuthorModel).
 * Fetches authors from repository in batch to prevent N+1 queries.
 */
@Slf4j
@RequiredArgsConstructor
@Component
public class AuthorBatchLoader implements RegisterableLoader<UUID, AuthorModel> {

    public static final String REGISTRY_KEY = "authorBatchLoader";

    private final AuthorRepository authorRepository;

    /**
     * Load authors by IDs in batch.
     *
     * @param authorIds set of author UUIDs to load
     * @param env batch loader environment for context
     * @return Publisher that emits a map of UUID to AuthorModel
     */
    public Publisher<Map<UUID, AuthorModel>> load(Set<UUID> authorIds, BatchLoaderEnvironment env) {
        log.debug("AuthorBatchLoader loading {}", kv("count", authorIds.size()));

        return Mono.fromCallable(() -> authorRepository.findByIds(java.util.List.copyOf(authorIds)))
                .map(entities -> {
                    Map<UUID, AuthorModel> models = entities.stream()
                            .filter(Objects::nonNull)
                            .collect(Collectors.toMap(Entity::id, AuthorModel::fromEntity));

                    // Guarantee all keys exist (required by DataLoader)
                    authorIds.forEach(id -> models.putIfAbsent(id, null));

                    return models;
                });
    }

    @Override
    public void register(BatchLoaderRegistry registry) {
        registry.forTypePair(UUID.class, AuthorModel.class)
                .withName(REGISTRY_KEY)
                .registerMappedBatchLoader((ids, env) -> Mono.from(load(ids, env)));
    }
}
