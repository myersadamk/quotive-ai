package io.github.myersadamk.quotive.api.adapter.graphql.dataloader;

import static net.logstash.logback.argument.StructuredArguments.kv;

import io.github.myersadamk.quotive.api.adapter.graphql.model.QuoteModel;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.domain.quote.QuoteQueryService;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dataloader.BatchLoaderEnvironment;
import org.reactivestreams.Publisher;
import org.springframework.graphql.execution.BatchLoaderRegistry;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Batch loader for Quote entities (UUID → QuoteModel).
 * Fetches quotes from service in batch to prevent N+1 queries.
 */
@Slf4j
@RequiredArgsConstructor
@Component
public class QuoteBatchLoader implements RegisterableLoader<UUID, QuoteModel> {

    public static final String REGISTRY_KEY = "quoteBatchLoader";

    private final QuoteQueryService quoteQueryService;

    /**
     * Load quotes by IDs in batch.
     *
     * @param quoteIds set of quote UUIDs to load
     * @param env batch loader environment for context
     * @return Publisher that emits a map of UUID to QuoteModel
     */
    public Publisher<Map<UUID, QuoteModel>> load(Set<UUID> quoteIds, BatchLoaderEnvironment env) {
        log.debug("QuoteBatchLoader loading {}", kv("count", quoteIds.size()));

        return Mono.fromCallable(() -> quoteQueryService.findByIds(List.copyOf(quoteIds)))
                .map(entities -> {
                    Map<UUID, QuoteModel> models = entities.stream()
                            .filter(Objects::nonNull)
                            .collect(Collectors.toMap(Entity::id, QuoteModel::fromEntity));

                    // Guarantee all keys exist (required by DataLoader)
                    quoteIds.forEach(id -> models.putIfAbsent(id, null));

                    return models;
                });
    }

    @Override
    public void register(BatchLoaderRegistry registry) {
        registry.forTypePair(UUID.class, QuoteModel.class)
                .withName(REGISTRY_KEY)
                .registerMappedBatchLoader((ids, env) -> Mono.from(load(ids, env)));
    }
}
