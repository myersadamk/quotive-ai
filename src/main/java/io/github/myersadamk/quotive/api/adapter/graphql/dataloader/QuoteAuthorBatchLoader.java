package io.github.myersadamk.quotive.api.adapter.graphql.dataloader;

import static net.logstash.logback.argument.StructuredArguments.kv;

import io.github.myersadamk.quotive.api.adapter.graphql.model.AuthorModel;
import io.github.myersadamk.quotive.data.repository.AuthorRepository;
import java.util.List;
import java.util.Map;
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
 * Batch loader for Quote → Author relationship (quoteId → AuthorModel).
 * Loads the primary author for each quote to prevent N+1 queries.
 *
 * <p>Note: Currently assumes one author per quote (returns first if multiple).
 * Future enhancement could support multiple authors per quote.
 */
@Slf4j
@RequiredArgsConstructor
@Component
public class QuoteAuthorBatchLoader implements RegisterableLoader<UUID, AuthorModel> {

    public static final String REGISTRY_KEY = "quoteAuthorBatchLoader";

    private final AuthorRepository authorRepository;

    /**
     * Load authors by quote IDs in batch.
     *
     * @param quoteIds set of quote UUIDs to load authors for
     * @param env batch loader environment for context
     * @return Publisher that emits a map of quote UUID to AuthorModel
     */
    public Publisher<Map<UUID, AuthorModel>> load(Set<UUID> quoteIds, BatchLoaderEnvironment env) {
        log.debug("QuoteAuthorBatchLoader loading {}", kv("count", quoteIds.size()));

        return Mono.fromCallable(() -> authorRepository.findAuthorsByQuoteIds(List.copyOf(quoteIds)))
                .map(quoteAuthorMap -> {
                    // Convert Entity<UUID, Author> to AuthorModel, taking first author per quote
                    Map<UUID, AuthorModel> result = quoteAuthorMap.entrySet().stream()
                            .filter(entry -> !entry.getValue().isEmpty())
                            .collect(Collectors.toMap(
                                    Map.Entry::getKey,
                                    entry -> AuthorModel.fromEntity(
                                            entry.getValue().get(0))));

                    // Guarantee all keys exist (required by DataLoader)
                    quoteIds.forEach(id -> result.putIfAbsent(id, null));

                    return result;
                });
    }

    @Override
    public void register(BatchLoaderRegistry registry) {
        registry.forTypePair(UUID.class, AuthorModel.class)
                .withName(REGISTRY_KEY)
                .registerMappedBatchLoader((ids, env) -> Mono.from(load(ids, env)));
    }
}
