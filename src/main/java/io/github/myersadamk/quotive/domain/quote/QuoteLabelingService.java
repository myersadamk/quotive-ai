package io.github.myersadamk.quotive.domain.quote;

import static net.logstash.logback.argument.StructuredArguments.keyValue;

import io.github.myersadamk.quotive.config.LabelingConfig;
import io.github.myersadamk.quotive.config.TaxonomyConfig;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.repository.QuoteRepository;
import io.github.myersadamk.quotive.domain.label.*;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import io.github.myersadamk.quotive.domain.quote.model.QuoteAndLabelEdge;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Orchestrates labeling for multiple quotes across multiple pillars.
 *
 * <p><strong>Responsibilities:</strong>
 * <ul>
 *   <li>Find quotes needing labeling based on mode and pillars</li>
 *   <li>Run {@link Labeler} in parallel for each quote+pillar</li>
 *   <li>Persist successful labels via {@link LabelRegistry}</li>
 *   <li>Aggregate and return statistics</li>
 * </ul>
 *
 * <p><strong>Not responsible for:</strong>
 * <ul>
 *   <li>Individual labeling logic (handled by {@link Labeler})</li>
 *   <li>HTTP concerns (handled by controller)</li>
 * </ul>
 *
 * <p><strong>Transaction note:</strong> This service does NOT use @Transactional
 * because it spawns async tasks via CompletableFuture. Each downstream component
 * (Labeler filters, LabelRegistry, repositories) manages its own transaction boundary.
 * Using @Transactional here would cause connection pool issues when async tasks
 * outlive the parent transaction.
 */
@Slf4j
@Service
public class QuoteLabelingService {

    private final QuoteRepository quoteRepository;
    private final Labeler labeler;
    private final LabelRegistry labelRegistry;
    private final LabelingConfig labelingConfig;
    private final TaxonomyConfig taxonomyConfig;
    private final ExecutorService executor;

    public QuoteLabelingService(
            QuoteRepository quoteRepository,
            Labeler labeler,
            LabelRegistry labelRegistry,
            LabelingConfig labelingConfig,
            TaxonomyConfig taxonomyConfig) {
        this.quoteRepository = quoteRepository;
        this.labeler = labeler;
        this.labelRegistry = labelRegistry;
        this.labelingConfig = labelingConfig;
        this.taxonomyConfig = taxonomyConfig;
        this.executor = Executors.newFixedThreadPool(labelingConfig.concurrency());
    }

    /**
     * Label quotes for specified pillars.
     *
     * @param includePillars pillars to label (empty = all pillars)
     * @param excludePillars pillars to skip (applied after include)
     * @param mode MISSING_ONLY or ALL
     * @param limit maximum quotes to process
     * @return statistics about the labeling run
     */
    public LabelingStats label(List<String> includePillars, List<String> excludePillars, LabelingMode mode, int limit) {

        // Resolve which pillars to process
        List<String> pillars = resolvePillars(includePillars, excludePillars);
        if (pillars.isEmpty()) {
            log.warn("No pillars to process after applying include/exclude filters");
            return new LabelingStats(0, 0, 0, 0);
        }

        log.info(
                "Starting labeling run",
                keyValue("requestedLimit", limit),
                keyValue("batchSize", labelingConfig.batchSize()),
                keyValue("pillars", pillars),
                keyValue("mode", mode));

        // Process quotes in batches to bound memory usage
        int totalLabelsAssigned = 0;
        int totalNewLabels = 0;
        int totalFailures = 0;
        int totalQuotesProcessed = 0;
        int remainingQuotes = limit;

        while (remainingQuotes > 0) {
            // Fetch next batch (bounded by batchSize)
            int batchLimit = Math.min(labelingConfig.batchSize(), remainingQuotes);
            List<Entity<UUID, Quote>> batch = findQuotesToLabel(pillars, mode, batchLimit);

            if (batch.isEmpty()) {
                log.info("No more quotes found needing labels", keyValue("totalProcessed", totalQuotesProcessed));
                break;
            }

            log.debug(
                    "Processing batch",
                    keyValue("batchSize", batch.size()),
                    keyValue("totalProcessed", totalQuotesProcessed),
                    keyValue("remaining", remainingQuotes));

            // Process this batch
            var batchStats = processBatch(batch, pillars);

            // Accumulate statistics
            totalQuotesProcessed += batchStats.quotesProcessed();
            totalLabelsAssigned += batchStats.labelsAssigned();
            totalNewLabels += batchStats.newLabelsCreated();
            totalFailures += batchStats.failures();

            // Update remaining count
            remainingQuotes -= batch.size();

            // If we got fewer quotes than requested, we've processed all available quotes
            if (batch.size() < batchLimit) {
                log.info("Processed all available quotes", keyValue("totalProcessed", totalQuotesProcessed));
                break;
            }
        }

        var finalStats = new LabelingStats(totalQuotesProcessed, totalLabelsAssigned, totalNewLabels, totalFailures);

        log.info(
                "Labeling run complete",
                keyValue("quotesProcessed", finalStats.quotesProcessed()),
                keyValue("labelsAssigned", finalStats.labelsAssigned()),
                keyValue("newLabels", finalStats.newLabelsCreated()),
                keyValue("failures", finalStats.failures()));

        return finalStats;
    }

    /**
     * Process a single batch of quotes for all specified pillars.
     *
     * @param quotes batch of quotes to label
     * @param pillars pillars to label for each quote
     * @return statistics for this batch
     */
    private LabelingStats processBatch(List<Entity<UUID, Quote>> quotes, List<String> pillars) {
        // Create labeling requests for all quote+pillar combinations in this batch
        List<LabelingRequest> requests = new ArrayList<>();
        for (Entity<UUID, Quote> quote : quotes) {
            for (String pillar : pillars) {
                requests.add(new LabelingRequest(quote, pillar));
            }
        }

        // Run all requests in parallel
        List<CompletableFuture<LabelingResult>> futures = requests.stream()
                .map(req -> CompletableFuture.supplyAsync(() -> labeler.label(req), executor))
                .toList();

        // Collect results
        List<LabelingResult> results =
                futures.stream().map(CompletableFuture::join).toList();

        // Persist successful results
        int labelsAssigned = 0;
        int newLabels = 0;
        int failures = 0;

        for (LabelingResult result : results) {
            if (result.isSuccess()) {
                persistLabel(result);
                labelsAssigned++;
                if (result.isNewLabel()) {
                    newLabels++;
                }
            } else {
                failures++;
                log.warn(
                        "Labeling failed",
                        keyValue("quoteId", result.quoteId()),
                        keyValue("pillar", result.pillar()),
                        keyValue("error", result.error()));
            }
        }

        return new LabelingStats(quotes.size(), labelsAssigned, newLabels, failures);
    }

    private List<String> resolvePillars(List<String> include, List<String> exclude) {
        List<String> allPillars = taxonomyConfig.pillarNames();

        // Start with include list, or all pillars if empty
        Set<String> pillars = include.isEmpty() ? Set.copyOf(allPillars) : Set.copyOf(include);

        // Validate included pillars exist
        for (String pillar : pillars) {
            if (!allPillars.contains(pillar)) {
                log.warn("Unknown pillar in include list: {}", pillar);
            }
        }

        // Remove excluded pillars
        Set<String> excluded = Set.copyOf(exclude);
        return pillars.stream().filter(p -> !excluded.contains(p)).sorted().collect(Collectors.toList());
    }

    private List<Entity<UUID, Quote>> findQuotesToLabel(List<String> pillars, LabelingMode mode, int limit) {
        return switch (mode) {
            case MISSING_ONLY -> quoteRepository.findQuotesMissingPillarLabels(pillars, limit);
            case ALL -> quoteRepository.findAll(limit, 0);
        };
    }

    private void persistLabel(LabelingResult result) {
        // Build label key in format "pillar.value" (e.g., "mood.calm")
        String labelKey = result.pillar() + "." + result.value();

        // Register label (creates if needed) and get its ID
        UUID labelId = labelRegistry.registerLabel(labelKey);

        // Create edge connecting quote to label
        var edge = new QuoteAndLabelEdge(
                result.quoteId(),
                labelId,
                labelingConfig.modelName(),
                labelingConfig.modelVersion(),
                null, // confidence not tracked in new system
                result.rationale());

        labelRegistry.persistEdge(List.of(edge));
    }

    /**
     * Statistics from a labeling run.
     *
     * @param quotesProcessed number of quotes that were labeled
     * @param labelsAssigned number of labels successfully assigned
     * @param newLabelsCreated number of new taxonomy values discovered
     * @param failures number of labeling attempts that failed
     */
    public record LabelingStats(int quotesProcessed, int labelsAssigned, int newLabelsCreated, int failures) {}
}
