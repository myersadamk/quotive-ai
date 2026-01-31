package io.github.myersadamk.quotive.api.adapter.graphql.controller;

import static net.logstash.logback.argument.StructuredArguments.kv;

import graphql.schema.DataFetchingEnvironment;
import io.github.myersadamk.quotive.api.adapter.graphql.dataloader.QuoteAuthorBatchLoader;
import io.github.myersadamk.quotive.api.adapter.graphql.dataloader.QuoteBatchLoader;
import io.github.myersadamk.quotive.api.adapter.graphql.dataloader.QuoteLabelsWithEdgeDataBatchLoader;
import io.github.myersadamk.quotive.api.adapter.graphql.model.AuthorModel;
import io.github.myersadamk.quotive.api.adapter.graphql.model.LabelModel;
import io.github.myersadamk.quotive.api.adapter.graphql.model.QuoteModel;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.domain.quote.QuoteQueryService;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import lombok.extern.slf4j.Slf4j;
import org.dataloader.DataLoader;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.stereotype.Controller;

/**
 * GraphQL controller for quote queries and field resolution.
 * Uses DataLoaders exclusively for entity fetching to prevent N+1 queries.
 *
 * <p>Returns QuoteModel DTOs that expose the full domain Quote interface.
 * Model classes are thin adapters for DataLoader type system and GraphQL ID conversion.
 *
 * <p>This controller handles both root quote queries and nested field resolution (Quote.labels).
 */
@Slf4j
@Controller
public class QuoteQueryController {

    private final QuoteQueryService quoteQueryService;

    public QuoteQueryController(QuoteQueryService quoteQueryService) {
        this.quoteQueryService = quoteQueryService;
    }

    /**
     * Get a quote by ID via DataLoader.
     *
     * @param id quote UUID as string
     * @param env DataFetchingEnvironment to access DataLoader
     * @return CompletableFuture of quote model or null if not found
     */
    @QueryMapping
    public CompletableFuture<QuoteModel> quote(@Argument String id, DataFetchingEnvironment env) {
        UUID quoteId = UUID.fromString(id);
        log.debug("quote query {}", kv("quoteId", quoteId));

        DataLoader<UUID, QuoteModel> loader = env.getDataLoader(QuoteBatchLoader.REGISTRY_KEY);
        return loader.load(quoteId);
    }

    /**
     * Fetch multiple quotes with optional filters and pagination.
     *
     * @param tags optional list of label keys to filter by
     * @param userId optional user ID for personalization
     * @param limit maximum number of results (default 20)
     * @param offset offset for pagination (default 0)
     * @param env DataFetchingEnvironment to access DataLoader
     * @return CompletableFuture of list of quote models
     */
    @QueryMapping
    public CompletableFuture<List<QuoteModel>> fetchQuotes(
            @Argument List<String> tags,
            @Argument String userId,
            @Argument Integer limit,
            @Argument Integer offset,
            DataFetchingEnvironment env) {
        int resolvedLimit = limit != null ? limit : 20;
        int resolvedOffset = offset != null ? offset : 0;
        UUID userUuid = userId != null ? UUID.fromString(userId) : null;
        List<String> tagList = tags != null ? tags : List.of();

        log.debug(
                "fetchQuotes query {}",
                kv("tags", tagList),
                kv("userId", userUuid),
                kv("limit", resolvedLimit),
                kv("offset", resolvedOffset));

        // Fetch quote entities matching filters
        List<Entity<UUID, Quote>> entities =
                quoteQueryService.fetchQuotes(tagList, userUuid, resolvedLimit, resolvedOffset);

        // Extract IDs and batch load via DataLoader
        List<UUID> quoteIds = entities.stream().map(Entity::id).toList();
        DataLoader<UUID, QuoteModel> loader = env.getDataLoader(QuoteBatchLoader.REGISTRY_KEY);

        return loader.loadMany(quoteIds);
    }

    /**
     * Resolve Quote.labels field using DataLoader that fetches labels with edge data.
     *
     * <p>Single-step batching via quoteLabelsWithEdgeDataLoader DataLoader:
     * Loads labels with confidence and rationale from quote_label join in one query.
     *
     * @param quote source QuoteModel from parent resolver
     * @param env DataFetchingEnvironment to access DataLoaders
     * @return CompletableFuture of list of LabelModel values with confidence and rationale
     */
    @SchemaMapping(typeName = "Quote", field = "labels")
    public CompletableFuture<List<LabelModel>> labels(QuoteModel quote, DataFetchingEnvironment env) {
        log.debug("Resolving Quote.labels {}", kv("quoteId", quote.id()));

        return parseQuoteId(quote)
                .map(quoteId -> {
                    DataLoader<UUID, QuoteLabelsWithEdgeDataBatchLoader.LoadedLabels> loader =
                            env.getDataLoader(QuoteLabelsWithEdgeDataBatchLoader.REGISTRY_KEY);

                    if (loader == null) {
                        log.error(
                                "Labels loader not found {}",
                                kv("loaderName", QuoteLabelsWithEdgeDataBatchLoader.REGISTRY_KEY),
                                kv("quoteId", quoteId));
                        return CompletableFuture.completedFuture(List.<LabelModel>of());
                    }

                    return loader.load(quoteId)
                            .thenApply(wrapper -> wrapper.values() != null ? wrapper.values() : List.<LabelModel>of())
                            .exceptionally(ex -> {
                                log.error(
                                        "Labels loader failed {}",
                                        kv("quoteId", quoteId),
                                        kv("error", ex.getMessage()),
                                        ex);
                                return List.of();
                            });
                })
                .orElseGet(() -> {
                    log.warn("Failed to parse quote ID, returning empty list {}", kv("quoteId", quote.id()));
                    return CompletableFuture.completedFuture(List.of());
                });
    }

    /**
     * Resolve Quote.author field using DataLoader.
     *
     * @param quote source QuoteModel from parent resolver
     * @param env DataFetchingEnvironment to access DataLoaders
     * @return CompletableFuture of AuthorModel or null if no author linked
     */
    @SchemaMapping(typeName = "Quote", field = "author")
    public CompletableFuture<AuthorModel> author(QuoteModel quote, DataFetchingEnvironment env) {
        log.debug("Resolving Quote.author {}", kv("quoteId", quote.id()));

        return parseQuoteId(quote)
                .map(quoteId -> {
                    DataLoader<UUID, AuthorModel> loader = env.getDataLoader(QuoteAuthorBatchLoader.REGISTRY_KEY);

                    if (loader == null) {
                        log.error(
                                "Author loader not found {}",
                                kv("loaderName", QuoteAuthorBatchLoader.REGISTRY_KEY),
                                kv("quoteId", quoteId));
                        return CompletableFuture.completedFuture((AuthorModel) null);
                    }

                    return loader.load(quoteId).exceptionally(ex -> {
                        log.error("Author loader failed {}", kv("quoteId", quoteId), kv("error", ex.getMessage()), ex);
                        return null;
                    });
                })
                .orElseGet(() -> {
                    log.warn("Failed to parse quote ID, returning null {}", kv("quoteId", quote.id()));
                    return CompletableFuture.completedFuture(null);
                });
    }

    /**
     * Parse quote ID from QuoteModel, logging errors if parsing fails.
     */
    private Optional<UUID> parseQuoteId(QuoteModel quote) {
        try {
            return Optional.of(UUID.fromString(quote.id()));
        } catch (IllegalArgumentException e) {
            log.error("Failed to parse quote ID as UUID {}", kv("quoteId", quote.id()), kv("error", e.getMessage()), e);
            return Optional.empty();
        }
    }
}
