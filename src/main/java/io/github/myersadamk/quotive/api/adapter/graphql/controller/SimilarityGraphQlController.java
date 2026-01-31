package io.github.myersadamk.quotive.api.adapter.graphql.controller;

import io.github.myersadamk.quotive.api.adapter.graphql.model.QuoteModel;
import io.github.myersadamk.quotive.domain.quote.QuoteSimilarityService;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

/**
 * GraphQL controller for semantic similarity queries.
 */
@Slf4j
@RequiredArgsConstructor
@Controller
public class SimilarityGraphQlController {

    private final QuoteSimilarityService quoteSimilarityService;

    /**
     * Find quotes semantically similar to the given quote.
     *
     * @param quoteId source quote UUID
     * @param limit maximum number of results (default 5)
     * @return list of similar quotes
     */
    @QueryMapping
    public List<QuoteModel> similarQuotes(@Argument UUID quoteId, @Argument Integer limit) {
        int resolvedLimit = limit != null ? limit : 5;

        return quoteSimilarityService.findSimilar(quoteId, resolvedLimit).stream()
                .map(QuoteModel::fromEntity)
                .toList();
    }

    /**
     * Search for quotes semantically similar to the given text query.
     *
     * @param query text to search for
     * @param tags optional label keys to filter results
     * @param limit maximum number of results (default 10)
     * @return list of matching quotes
     */
    @QueryMapping
    public List<QuoteModel> searchQuotes(@Argument String query, @Argument List<String> tags, @Argument Integer limit) {
        int resolvedLimit = limit != null ? limit : 10;

        return quoteSimilarityService.searchByText(query, tags, resolvedLimit).stream()
                .map(QuoteModel::fromEntity)
                .toList();
    }
}
