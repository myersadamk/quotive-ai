package io.github.myersadamk.quotive.api.adapter.graphql.controller;

import static net.logstash.logback.argument.StructuredArguments.kv;

import graphql.schema.DataFetchingEnvironment;
import io.github.myersadamk.quotive.api.adapter.graphql.dataloader.LabelBatchLoader;
import io.github.myersadamk.quotive.api.adapter.graphql.model.LabelModel;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.domain.label.LabelQueryService;
import io.github.myersadamk.quotive.domain.label.model.Label;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import lombok.extern.slf4j.Slf4j;
import org.dataloader.DataLoader;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

/**
 * GraphQL controller for label queries.
 * Uses DataLoaders exclusively for entity fetching to prevent N+1 queries.
 *
 * <p>This controller is GraphQL-specific and lives in the presentation layer.
 * It keeps GraphQL annotations and schema concerns isolated from domain logic.
 *
 * <p><strong>DataLoader Usage:</strong>
 * All label fetches go through the centrally registered label DataLoader.
 * Never directly call repositories or services from resolvers.
 */
@Slf4j
@Controller
public class LabelQueryController {

    private final LabelQueryService labelQueryService;

    public LabelQueryController(LabelQueryService labelQueryService) {
        this.labelQueryService = labelQueryService;
    }

    /**
     * Get all labels in the catalog via DataLoader batching.
     * First fetches label entities from service, then batches loading via DataLoader.
     *
     * @param env DataFetchingEnvironment to access DataLoader
     * @return CompletableFuture of list of all label models
     */
    @QueryMapping
    public CompletableFuture<List<LabelModel>> labels(DataFetchingEnvironment env) {
        log.debug("labels query");

        // Fetch all label entities
        List<Entity<UUID, Label>> entities = labelQueryService.findAll();
        List<UUID> labelIds = entities.stream().map(Entity::id).toList();

        // TODO: we may be able to improve this with a small wrapper around env;
        // it would automatically throw a DataLoaderNotFoundException when null is returned
        DataLoader<UUID, LabelModel> loader = env.getDataLoader(LabelBatchLoader.REGISTRY_KEY);

        return loader.loadMany(labelIds);
    }

    /**
     * Get labels filtered by category via DataLoader batching.
     * First fetches filtered label entities from service, then batches loading via DataLoader.
     *
     * @param category label category (e.g., "mood", "topic", "tone")
     * @param env DataFetchingEnvironment to access DataLoader
     * @return CompletableFuture of list of label models in the specified category
     */
    @QueryMapping
    public CompletableFuture<List<LabelModel>> labelsByCategory(
            @Argument String category, DataFetchingEnvironment env) {
        log.debug("labelsByCategory query {}", kv("category", category));

        // Fetch filtered label entities
        List<Entity<UUID, Label>> entities = labelQueryService.findByCategory(category);
        List<UUID> labelIds = entities.stream().map(Entity::id).toList();

        // Batch load via DataLoader
        DataLoader<UUID, LabelModel> loader = env.getDataLoader(LabelBatchLoader.REGISTRY_KEY);

        return loader.loadMany(labelIds);
    }
}
