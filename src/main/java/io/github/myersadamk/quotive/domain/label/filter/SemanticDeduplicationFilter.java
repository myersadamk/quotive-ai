package io.github.myersadamk.quotive.domain.label.filter;

import static net.logstash.logback.argument.StructuredArguments.keyValue;

import io.github.myersadamk.quotive.domain.label.taxonomy.LabelEmbeddingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Filter that checks semantic similarity before accepting new label values.
 *
 * <p>When the LLM suggests a new value that isn't in the taxonomy:
 * <ol>
 *   <li>Check the substitution cache for a prior mapping</li>
 *   <li>If not cached, generate an embedding for the suggested value</li>
 *   <li>Find the nearest existing label in the same pillar</li>
 *   <li>If similarity >= threshold, substitute with the canonical label and cache the mapping</li>
 *   <li>If below threshold:
 *       <ul>
 *         <li>Growable pillars: defer to NewValueAcceptanceFilter to add it</li>
 *         <li>Non-growable pillars: reject (no sufficiently similar canonical label)</li>
 *       </ul>
 *   </li>
 * </ol>
 *
 * <p>This prevents near-duplicates like "optimistic" and "hopeful" from proliferating.
 *
 * <p>The threshold is dynamic: as pillars fill up, thresholds become more aggressive,
 * increasing the likelihood of substitution.
 *
 * <p>The substitution cache avoids redundant embedding lookups when the LLM repeatedly
 * suggests the same non-canonical term.
 */
@Slf4j
@Component
@Order(3)
@RequiredArgsConstructor
public class SemanticDeduplicationFilter implements LabelResponseFilter {

    private final LabelEmbeddingService labelEmbeddingService;

    @Override
    public FilterResult filter(String rawValue, FilterContext ctx) {
        // 1. Check the substitution cache first
        var cachedSubstitution = labelEmbeddingService.findCachedSubstitution(ctx.pillar(), rawValue);
        if (cachedSubstitution.isPresent()) {
            var cached = cachedSubstitution.get();
            log.debug(
                    "Using cached substitution",
                    keyValue("pillar", ctx.pillar()),
                    keyValue("original", rawValue),
                    keyValue("canonical", cached.canonical()),
                    keyValue("hitCount", cached.hitCount()));
            return new FilterResult.Substitute(rawValue, cached.canonical());
        }

        // 2. Find the nearest existing label via embedding
        return labelEmbeddingService
                .findNearestInPillar(ctx.pillar(), rawValue)
                .map(nearest -> evaluateMatch(nearest, ctx, rawValue))
                .orElseGet(() -> handleNoEmbeddings(ctx, rawValue));
    }

    private FilterResult handleNoEmbeddings(FilterContext ctx, String rawValue) {
        // No embeddings in this pillar yet
        if (ctx.pillarConfig().isGrowable()) {
            log.debug(
                    "No embeddings in pillar, deferring to next filter",
                    keyValue("pillar", ctx.pillar()),
                    keyValue("value", rawValue));
            return new FilterResult.Defer("no embeddings in pillar for comparison");
        } else {
            // Non-growable pillar with no embeddings - this shouldn't happen in practice
            // (fixed pillars should have embeddings for all values), but handle defensively
            log.warn(
                    "Non-growable pillar has no embeddings",
                    keyValue("pillar", ctx.pillar()),
                    keyValue("value", rawValue));
            return new FilterResult.Reject(
                    "pillar '%s' is not growable and has no embeddings for comparison".formatted(ctx.pillar()));
        }
    }

    private FilterResult evaluateMatch(
            LabelEmbeddingService.SimilarityMatch nearest, FilterContext ctx, String rawValue) {
        double threshold = labelEmbeddingService.getEffectiveSimilarityThreshold(ctx.pillar());

        if (nearest.similarity() >= threshold) {
            // Near-duplicate found - substitute with canonical value and cache
            log.debug(
                    "Substituting near-duplicate",
                    keyValue("pillar", ctx.pillar()),
                    keyValue("suggested", rawValue),
                    keyValue("canonical", nearest.value()),
                    keyValue("similarity", "%.3f".formatted(nearest.similarity())),
                    keyValue("threshold", "%.3f".formatted(threshold)));

            // Cache for future lookups
            labelEmbeddingService.cacheSubstitution(ctx.pillar(), rawValue, nearest.value(), nearest.similarity());

            return new FilterResult.Substitute(rawValue, nearest.value());
        }

        // Below threshold - behavior depends on pillar growth type
        if (ctx.pillarConfig().isGrowable()) {
            // Growable pillar: this is a genuinely new concept, defer to NewValueAcceptanceFilter
            log.debug(
                    "Value below similarity threshold, deferring as new concept",
                    keyValue("pillar", ctx.pillar()),
                    keyValue("value", rawValue),
                    keyValue("nearestMatch", nearest.value()),
                    keyValue("similarity", "%.3f".formatted(nearest.similarity())),
                    keyValue("threshold", "%.3f".formatted(threshold)));

            return new FilterResult.Defer("below similarity threshold, new value allowed");
        } else {
            // Non-growable pillar: reject since no close enough match exists
            log.debug(
                    "Value below threshold for non-growable pillar, rejecting",
                    keyValue("pillar", ctx.pillar()),
                    keyValue("value", rawValue),
                    keyValue("nearestMatch", nearest.value()),
                    keyValue("similarity", "%.3f".formatted(nearest.similarity())),
                    keyValue("threshold", "%.3f".formatted(threshold)));

            return new FilterResult.Reject(
                    "pillar '%s' is not growable, no similar canonical label (nearest: '%s' @ %.3f, threshold: %.3f)"
                            .formatted(ctx.pillar(), nearest.value(), nearest.similarity(), threshold));
        }
    }
}
