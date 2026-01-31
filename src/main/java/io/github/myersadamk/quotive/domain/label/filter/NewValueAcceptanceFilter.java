package io.github.myersadamk.quotive.domain.label.filter;

import static net.logstash.logback.argument.StructuredArguments.keyValue;

import io.github.myersadamk.quotive.domain.label.taxonomy.DatabaseTaxonomyProvider;
import io.github.myersadamk.quotive.domain.label.taxonomy.LabelEmbeddingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Accepts new values for growable pillars and persists them to the taxonomy.
 *
 * <p>For pillars marked as growable, this filter accepts the new value,
 * adds it to the database, and generates an embedding for semantic search.
 * For non-growable pillars, it rejects.
 */
@Slf4j
@Component
@Order(4)
@RequiredArgsConstructor
public class NewValueAcceptanceFilter implements LabelResponseFilter {

    private final DatabaseTaxonomyProvider dbProvider;
    private final LabelEmbeddingService labelEmbeddingService;

    @Override
    public FilterResult filter(String rawValue, FilterContext ctx) {
        if (!ctx.pillarConfig().isGrowable()) {
            return new FilterResult.Reject(
                    "pillar '%s' is not growable, cannot accept new value '%s'".formatted(ctx.pillar(), rawValue));
        }

        // Persist the new value
        var label =
                dbProvider.addValue(ctx.pillar(), rawValue, ctx.pillarConfig().displayName());

        // Generate embedding for semantic deduplication
        try {
            labelEmbeddingService.ensureEmbedding(label.id(), rawValue);
        } catch (Exception e) {
            // Log but don't fail - embedding can be backfilled later
            log.warn(
                    "Failed to generate embedding for new label",
                    keyValue("labelId", label.id()),
                    keyValue("value", rawValue),
                    e);
        }

        return new FilterResult.Accept(rawValue);
    }
}
