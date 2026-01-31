package io.github.myersadamk.quotive.domain.quote;

import static net.logstash.logback.argument.StructuredArguments.kv;

import io.github.myersadamk.quotive.api.adapter.graphql.model.LabelModel;
import io.github.myersadamk.quotive.data.repository.LabelRepository;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Domain service for projecting quote-to-label relationships.
 * Orchestrates label repository calls for quote enrichment without exposing repository details.
 *
 * <p>This service encapsulates the knowledge of how quotes relate to labels,
 * keeping controllers and batch loaders focused on their specific concerns.
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class QuoteLabelProjectionService {

    private final LabelRepository labelRepository;

    /**
     * Batch load label IDs for multiple quotes.
     * Returns a map where each quote ID maps to its list of label IDs.
     *
     * @param quoteIds collection of quote UUIDs
     * @return map of quote ID to list of label IDs (empty list if quote has no labels)
     */
    public Map<UUID, List<UUID>> findLabelIdsByQuoteIds(Collection<UUID> quoteIds) {
        log.debug("Loading label IDs for quotes {}", kv("quoteCount", quoteIds.size()));

        final var associations = labelRepository.findLabelIdsByQuoteIds(List.copyOf(quoteIds));

        // Guarantee all requested quote IDs have an entry (even if empty)
        return quoteIds.stream()
                .collect(
                        Collectors.toMap(quoteId -> quoteId, quoteId -> associations.getOrDefault(quoteId, List.of())));
    }

    /**
     * Batch load full label entities for multiple quotes.
     * Returns a map where each quote ID maps to its list of LabelModel instances.
     * Each LabelModel includes confidence and rationale from the quote_label edge.
     *
     * @param quoteIds collection of quote UUIDs
     * @return map of quote ID to list of label models (empty list if quote has no labels)
     */
    public Map<UUID, List<LabelModel>> findLabelsByQuoteIds(Collection<UUID> quoteIds) {
        log.debug("Loading labels for quotes {}", kv("quoteCount", quoteIds.size()));

        // Load labels with edge data (confidence, rationale) in a single query
        final var labelsByQuoteId = labelRepository.findLabelsByQuoteIdsWithEdgeData(List.copyOf(quoteIds));

        log.debug("Loaded label entities with edge data {}", kv("quoteCount", quoteIds.size()));

        // Convert entities to models and ensure all requested quote IDs have an entry
        return quoteIds.stream()
                .collect(Collectors.toMap(
                        quoteId -> quoteId, quoteId -> labelsByQuoteId.getOrDefault(quoteId, List.of()).stream()
                                .map(LabelModel::fromEntity)
                                .toList()));
    }
}
