package io.github.myersadamk.quotive.api.adapter.graphql.dataloader;

import static net.logstash.logback.argument.StructuredArguments.kv;

import io.github.myersadamk.quotive.api.adapter.graphql.model.LabelModel;
import io.github.myersadamk.quotive.domain.quote.QuoteLabelProjectionService;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dataloader.BatchLoaderEnvironment;
import org.reactivestreams.Publisher;
import org.springframework.graphql.execution.BatchLoaderRegistry;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Batch loader for Quote→Label associations with full edge data (confidence, rationale).
 * Returns complete LabelModel instances rather than just IDs.
 *
 * <p>This loader fetches labels in a single query that joins quote_label with label,
 * preserving the confidence and rationale from the edge table.
 *
 * <p>This is a more efficient alternative to the two-step process of loading label IDs
 * and then loading label entities separately.
 */
@Slf4j
@RequiredArgsConstructor
@Component
public class QuoteLabelsWithEdgeDataBatchLoader
        implements RegisterableLoader<UUID, QuoteLabelsWithEdgeDataBatchLoader.LoadedLabels> {

    public static final String REGISTRY_KEY = "quoteLabelsWithEdgeDataBatchLoader";

    private final QuoteLabelProjectionService projectionService;

    /**
     * Wrapper record for loaded label model list with edge data used in DataLoader registration.
     */
    public record LoadedLabels(List<LabelModel> values) {}

    /**
     * Load quote→label associations with full edge data in batch.
     *
     * @param quoteIds set of quote UUIDs to load labels for
     * @param env      batch loader environment for context
     * @return Publisher that emits a map of quote UUID to LoadedLabels wrapper instances
     */
    public Publisher<Map<UUID, LoadedLabels>> load(Set<UUID> quoteIds, BatchLoaderEnvironment env) {
        log.debug("QuoteLabelsWithEdgeDataBatchLoader loading {}", kv("count", quoteIds.size()));

        return Mono.fromCallable(() -> projectionService.findLabelsByQuoteIds(quoteIds))
                .map(resultMap -> {
                    var mapped = resultMap.entrySet().stream()
                            .collect(java.util.stream.Collectors.toMap(
                                    Map.Entry::getKey, e -> new LoadedLabels(e.getValue())));

                    // Pad missing keys to satisfy DataLoader contract
                    quoteIds.forEach(id -> mapped.putIfAbsent(id, new LoadedLabels(List.of())));
                    return mapped;
                });
    }

    @Override
    public void register(BatchLoaderRegistry registry) {
        registry.forTypePair(UUID.class, LoadedLabels.class)
                .withName(REGISTRY_KEY)
                .registerMappedBatchLoader((ids, env) -> Mono.from(load(ids, env)));
    }
}
