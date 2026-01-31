package io.github.myersadamk.quotive.domain.quote;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.repository.QuoteRepository;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Query service for quotes.
 * Provides query APIs for controllers and DataLoaders.
 */
@RequiredArgsConstructor
@Service
public class QuoteQueryService {

    private final QuoteRepository quoteRepository;

    /**
     * Batch load quotes by their IDs.
     * Used by GraphQL DataLoader for efficient N+1 query resolution.
     *
     * @param ids list of quote UUIDs
     * @return list of quote entities in the same order as input IDs (null for missing quotes)
     */
    public List<Entity<UUID, Quote>> findByIds(List<UUID> ids) {
        return quoteRepository.findByIds(ids);
    }

    /**
     * Fetch multiple quotes with optional filters and pagination.
     * Returns quotes in random order to provide variety.
     *
     * @param labelKeys optional list of label keys to filter by (e.g., "mood.calm")
     * @param userId optional user ID for personalization (reserved for future use)
     * @param limit maximum number of results (default 20)
     * @param offset starting position for pagination (default 0)
     * @return list of quote entities matching the filters
     */
    public List<Entity<UUID, Quote>> fetchQuotes(List<String> labelKeys, UUID userId, int limit, int offset) {
        return quoteRepository.fetchQuotes(labelKeys, userId, limit, offset);
    }
}
