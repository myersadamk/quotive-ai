package io.github.myersadamk.quotive.domain.quote;

import static net.logstash.logback.argument.StructuredArguments.keyValue;

import io.github.myersadamk.quotive.config.EmbeddingConfig;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.repository.LabelRepository;
import io.github.myersadamk.quotive.data.repository.QuoteEmbeddingRepository;
import io.github.myersadamk.quotive.data.repository.QuoteRepository;
import io.github.myersadamk.quotive.domain.embed.EmbeddingNotFoundException;
import io.github.myersadamk.quotive.domain.embed.EmbeddingsNotReadyException;
import io.github.myersadamk.quotive.domain.label.model.Label;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service for finding semantically similar quotes using vector embeddings.
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class QuoteSimilarityService {

    private final QuoteEmbeddingRepository embeddingRepository;
    private final QuoteRepository quoteRepository;
    private final LabelRepository labelRepository;
    private final EmbeddingModel embeddingModel;
    private final EmbeddingConfig config;

    @Builder
    public record FindEmbeddingsQuery(List<Float> queryVector, String modelName, String modelVersion, int limit) {

        /**
         * Compact constructor with defaults for optional fields.
         */
        public FindEmbeddingsQuery {
            if (limit == 0) {
                limit = 10;
            }
        }
    }

    /**
     * Find quotes similar to the given quote using vector similarity search.
     *
     * @param quoteId source quote ID
     * @param limit maximum number of similar quotes to return
     * @return list of similar quotes, ordered by similarity (most similar first)
     * @throws EmbeddingNotFoundException if the source quote has no embedding
     */
    @Transactional(readOnly = true)
    public List<Entity<UUID, Quote>> findSimilar(UUID quoteId, int limit) {
        var queryEmbedding = embeddingRepository
                .findByQuoteId(quoteId, config.modelName(), config.modelVersion())
                .orElseThrow(() -> new EmbeddingNotFoundException(quoteId));

        var query = FindEmbeddingsQuery.builder()
                .queryVector(queryEmbedding.embedding())
                .modelName(config.modelName())
                .modelVersion(config.modelVersion())
                .limit(limit + 1) // +1 to account for self-match
                .build();

        var similarIds = embeddingRepository.search(query).stream()
                .filter(id -> !id.equals(quoteId)) // exclude source
                .limit(limit)
                .toList();

        return quoteRepository.findByIds(similarIds);
    }

    /**
     * Search for quotes semantically similar to the given text query.
     *
     * @param query text to search for
     * @param tags optional label keys to filter results (e.g., "mood.calm", "topic.courage")
     * @param limit maximum number of results to return
     * @return list of similar quotes, ordered by similarity (most similar first)
     * @throws EmbeddingsNotReadyException if no embeddings have been generated yet
     */
    @Transactional(readOnly = true)
    public List<Entity<UUID, Quote>> searchByText(String query, List<String> tags, int limit) {
        if (query == null || query.isBlank()) {
            return List.of();
        }

        // Check if embeddings exist
        if (embeddingRepository.countByModel(config.modelName(), config.modelVersion()) == 0) {
            throw new EmbeddingsNotReadyException();
        }

        log.debug("Searching quotes by text", keyValue("query", query), keyValue("tags", tags));

        // Generate embedding from query text
        var embeddingResponse = embeddingModel.call(new EmbeddingRequest(List.of(query), null));
        var queryVector = toFloatList(embeddingResponse.getResults().getFirst().getOutput());

        // Search for similar quotes (fetch extra if filtering by tags)
        boolean hasTagFilter = tags != null && !tags.isEmpty();
        int fetchLimit = hasTagFilter ? limit * 3 : limit;

        var searchQuery = FindEmbeddingsQuery.builder()
                .queryVector(queryVector)
                .modelName(config.modelName())
                .modelVersion(config.modelVersion())
                .limit(fetchLimit)
                .build();

        var similarIds = embeddingRepository.search(searchQuery);
        var quotes = quoteRepository.findByIds(similarIds);

        // Filter by tags if provided
        if (hasTagFilter) {
            quotes = filterByTags(quotes, new HashSet<>(tags), limit);
        }

        return quotes;
    }

    private List<Entity<UUID, Quote>> filterByTags(List<Entity<UUID, Quote>> quotes, Set<String> tags, int limit) {
        if (quotes.isEmpty()) {
            return quotes;
        }

        // Batch load labels for all quotes
        var quoteIds = quotes.stream().map(Entity::id).toList();
        var labelsByQuote = labelRepository.findLabelsByQuoteIdsWithEdgeData(quoteIds);

        // Filter quotes that have at least one matching tag
        var filtered = new ArrayList<Entity<UUID, Quote>>();
        for (var quote : quotes) {
            var labels = labelsByQuote.getOrDefault(quote.id(), List.of());
            boolean hasMatchingTag =
                    labels.stream().map(Entity::data).map(Label::key).anyMatch(tags::contains);

            if (hasMatchingTag) {
                filtered.add(quote);
                if (filtered.size() >= limit) {
                    break;
                }
            }
        }

        return filtered;
    }

    private List<Float> toFloatList(float[] array) {
        var result = new ArrayList<Float>(array.length);
        for (float f : array) {
            result.add(f);
        }
        return result;
    }
}
