package io.github.myersadamk.quotive.api.adapter.graphql.dataloader;

import static net.logstash.logback.argument.StructuredArguments.kv;

import io.github.myersadamk.quotive.api.adapter.graphql.model.LabelModel;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.domain.label.LabelQueryService;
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
 * Batch loader for Label entities (UUID → LabelModel).
 * Fetches labels from service in batch to prevent N+1 queries.
 */
@Slf4j
@RequiredArgsConstructor
@Component
public class LabelBatchLoader implements RegisterableLoader<UUID, LabelModel> {

    public static final String REGISTRY_KEY = "labelBatchLoader";

    private final LabelQueryService labelQueryService;

    /**
     * Load labels by IDs in batch.
     *
     * @param labelIds set of label UUIDs to load
     * @param env batch loader environment for context
     * @return Publisher that emits a map of UUID to LabelModel
     */
    public Publisher<Map<UUID, LabelModel>> load(Set<UUID> labelIds, BatchLoaderEnvironment env) {
        log.debug("LabelBatchLoader loading {}", kv("count", labelIds.size()));

        return Mono.fromCallable(() -> labelQueryService.findByIds(java.util.List.copyOf(labelIds)))
                .map(entities -> {
                    Map<UUID, LabelModel> models = entities.stream()
                            .filter(Objects::nonNull)
                            .collect(Collectors.toMap(Entity::id, LabelModel::fromEntity));

                    // Guarantee all keys exist (required by DataLoader)
                    labelIds.forEach(id -> models.putIfAbsent(id, null));

                    return models;
                });
    }

    @Override
    public void register(BatchLoaderRegistry registry) {
        registry.forTypePair(UUID.class, LabelModel.class)
                .withName(REGISTRY_KEY)
                .registerMappedBatchLoader((ids, env) -> Mono.from(load(ids, env)));
    }
}
