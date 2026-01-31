package io.github.myersadamk.quotive.domain.label.taxonomy;

import static net.logstash.logback.argument.StructuredArguments.keyValue;

import io.github.myersadamk.quotive.config.TaxonomyConfig;
import io.github.myersadamk.quotive.data.repository.LabelEmbeddingRepository;
import io.github.myersadamk.quotive.data.repository.LabelSubstitutionRepository;
import io.github.myersadamk.quotive.data.repository.LabelSubstitutionRepository.CachedSubstitution;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.stereotype.Service;

/**
 * Service for label embedding operations used in semantic deduplication.
 *
 * <p>Provides a composable API for:
 * <ul>
 *   <li>Finding nearest labels via similarity search</li>
 *   <li>Computing dynamic similarity thresholds per pillar</li>
 *   <li>Persisting label embeddings</li>
 *   <li>Backfilling missing embeddings</li>
 * </ul>
 *
 * <p>Used by:
 * <ul>
 *   <li>SemanticDeduplicationFilter - runtime similarity checks</li>
 *   <li>Admin endpoints - backfill and duplicate analysis</li>
 * </ul>
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class LabelEmbeddingService {

    private final EmbeddingModel embeddingModel;
    private final LabelEmbeddingRepository embeddingRepository;
    private final LabelSubstitutionRepository substitutionRepository;
    private final TaxonomyConfig taxonomyConfig;
    private final RuntimeTaxonomy runtimeTaxonomy;

    /**
     * Look up a cached substitution for a value.
     *
     * <p>If the LLM has suggested this value before and we found a canonical match,
     * we return the cached result to avoid redundant embedding lookups.
     *
     * @param pillar the pillar name
     * @param value the value to look up
     * @return cached substitution if present
     */
    public Optional<CachedSubstitution> findCachedSubstitution(String pillar, String value) {
        var cached = substitutionRepository.find(pillar, value);
        if (cached.isPresent()) {
            substitutionRepository.recordHit(pillar, value);
            log.debug(
                    "Substitution cache hit",
                    keyValue("pillar", pillar),
                    keyValue("original", value),
                    keyValue("canonical", cached.get().canonical()),
                    keyValue("hitCount", cached.get().hitCount() + 1));
        }
        return cached;
    }

    /**
     * Cache a substitution mapping for future lookups.
     *
     * @param pillar the pillar name
     * @param original the original (non-canonical) value
     * @param canonical the canonical value to substitute
     * @param similarity the similarity score that triggered the substitution
     */
    public void cacheSubstitution(String pillar, String original, String canonical, double similarity) {
        substitutionRepository.save(pillar, original, canonical, similarity);
        log.debug(
                "Cached substitution",
                keyValue("pillar", pillar),
                keyValue("original", original),
                keyValue("canonical", canonical),
                keyValue("similarity", "%.3f".formatted(similarity)));
    }

    /**
     * Get top substitutions by hit count for a pillar.
     * Useful for analytics - shows which LLM outputs need normalization most.
     *
     * @param pillar the pillar name
     * @param limit max results
     * @return top substitutions ordered by hit count
     */
    public List<CachedSubstitution> getTopSubstitutions(String pillar, int limit) {
        return substitutionRepository.findTopByHitCount(pillar, limit);
    }

    /**
     * Get all substitutions for a pillar.
     *
     * @param pillar the pillar name
     * @return all cached substitutions
     */
    public List<CachedSubstitution> getSubstitutions(String pillar) {
        return substitutionRepository.findByPillar(pillar);
    }

    /**
     * Embed a value and find the nearest existing label in the pillar.
     *
     * @param pillar the pillar to search within
     * @param value the value to find a match for
     * @return nearest match with similarity score, or empty if pillar has no embeddings
     */
    public Optional<SimilarityMatch> findNearestInPillar(String pillar, String value) {
        float[] embedding = embed(value);
        return embeddingRepository
                .findNearest(pillar, embedding)
                .map(m -> new SimilarityMatch(m.labelId(), m.value(), m.similarity()));
    }

    /**
     * Compute the effective similarity threshold for a pillar.
     *
     * <p>Formula: effective = base - (count / denominator) * adjustment
     * <ul>
     *   <li>CAPPED pillars: denominator = maxValues (hard cap)</li>
     *   <li>UNLIMITED pillars: denominator = softTarget (for threshold calc only)</li>
     *   <li>FIXED pillars: returns 1.0 (exact match only, no dedupe)</li>
     * </ul>
     *
     * <p>As a pillar fills up, the threshold drops, making merging more aggressive.
     *
     * @param pillar the pillar name
     * @return effective similarity threshold (0.0 to 1.0)
     */
    public double getEffectiveSimilarityThreshold(String pillar) {
        var pillarConfig = taxonomyConfig.getPillar(pillar);
        if (pillarConfig == null || !pillarConfig.isGrowable()) {
            return 1.0; // Fixed pillars: exact match only
        }

        double baseThreshold = pillarConfig.similarity() != null
                ? pillarConfig.similarity().baseThreshold()
                : taxonomyConfig.getEffectiveSimilarityConfig().getDefaultThreshold();

        int currentCount = runtimeTaxonomy.getAllowedValues(pillar).size();
        int denominator = pillarConfig.growth().getThresholdDenominator();
        double fillRatio = Math.min(1.0, (double) currentCount / denominator);

        double adjustment = taxonomyConfig.getEffectiveSimilarityConfig().getDynamicAdjustment();
        double effectiveThreshold = baseThreshold - (fillRatio * adjustment);

        // Log warning if capped pillar exceeds cap
        if (pillarConfig.isCapped() && currentCount > pillarConfig.growth().maxValues()) {
            log.warn(
                    "Pillar exceeded cap, dedupe recommended",
                    keyValue("pillar", pillar),
                    keyValue("current", currentCount),
                    keyValue("cap", pillarConfig.growth().maxValues()));
        }

        return effectiveThreshold;
    }

    /**
     * Embed a label and persist to label_embedding table.
     * Idempotent - skips if embedding already exists.
     *
     * @param labelId the label UUID
     * @param value the label value to embed
     */
    public void ensureEmbedding(UUID labelId, String value) {
        if (embeddingRepository.exists(labelId)) {
            return;
        }
        float[] embedding = embed(value);
        String modelName = taxonomyConfig.getEffectiveSimilarityConfig().embeddingModel();
        embeddingRepository.save(labelId, embedding, modelName);
    }

    /**
     * Batch embed labels missing embeddings.
     *
     * @return result with count of labels processed
     */
    public BackfillResult backfillMissing() {
        var missingLabels = embeddingRepository.findLabelIdsMissingEmbedding();

        if (missingLabels.isEmpty()) {
            log.info("No labels missing embeddings");
            return new BackfillResult(0, 0);
        }

        log.info("Backfilling embeddings", keyValue("count", missingLabels.size()));

        int success = 0;
        int failed = 0;

        for (var entry : missingLabels.entrySet()) {
            try {
                ensureEmbedding(entry.getKey(), entry.getValue());
                success++;
            } catch (Exception e) {
                log.error(
                        "Failed to embed label",
                        keyValue("labelId", entry.getKey()),
                        keyValue("value", entry.getValue()),
                        e);
                failed++;
            }
        }

        log.info("Backfill complete", keyValue("success", success), keyValue("failed", failed));

        return new BackfillResult(success, failed);
    }

    /**
     * Find similar label pairs within a pillar above the effective threshold.
     *
     * @param pillar the pillar to analyze
     * @return list of similar pairs with their similarity scores
     */
    public List<LabelEmbeddingRepository.SimilarPair> findSimilarPairs(String pillar) {
        double threshold = getEffectiveSimilarityThreshold(pillar);
        return embeddingRepository.findSimilarPairs(pillar, threshold);
    }

    /**
     * Find similar label pairs within a pillar using a custom threshold.
     *
     * @param pillar the pillar to analyze
     * @param threshold minimum similarity threshold
     * @return list of similar pairs with their similarity scores
     */
    public List<LabelEmbeddingRepository.SimilarPair> findSimilarPairs(String pillar, double threshold) {
        return embeddingRepository.findSimilarPairs(pillar, threshold);
    }

    /**
     * Get statistics about label embeddings per pillar.
     *
     * @param pillar the pillar name
     * @return statistics including count and threshold
     */
    public PillarStats getPillarStats(String pillar) {
        long embeddingCount = embeddingRepository.countByPillar(pillar);
        int totalLabels = runtimeTaxonomy.getAllowedValues(pillar).size();
        double effectiveThreshold = getEffectiveSimilarityThreshold(pillar);

        var pillarConfig = taxonomyConfig.getPillar(pillar);
        Integer cap = pillarConfig != null && pillarConfig.isCapped()
                ? pillarConfig.growth().maxValues()
                : null;

        return new PillarStats(pillar, totalLabels, embeddingCount, effectiveThreshold, cap);
    }

    private float[] embed(String value) {
        var request = new EmbeddingRequest(List.of(value), null);
        var response = embeddingModel.call(request);
        return response.getResults().get(0).getOutput();
    }

    /**
     * Result of a similarity search.
     *
     * @param labelId the matching label's UUID
     * @param value the label value (without pillar prefix)
     * @param similarity cosine similarity [0, 1] where 1 is identical
     */
    public record SimilarityMatch(UUID labelId, String value, double similarity) {}

    /**
     * Result of a backfill operation.
     *
     * @param success count of labels successfully embedded
     * @param failed count of labels that failed to embed
     */
    public record BackfillResult(int success, int failed) {
        public int total() {
            return success + failed;
        }
    }

    /**
     * Statistics for a pillar's embedding status.
     *
     * @param pillar pillar name
     * @param totalLabels total labels in the pillar
     * @param embeddingCount count of labels with embeddings
     * @param effectiveThreshold current dynamic threshold
     * @param cap max values for capped pillars, null otherwise
     */
    public record PillarStats(
            String pillar, int totalLabels, long embeddingCount, double effectiveThreshold, Integer cap) {

        public boolean isFullyCovered() {
            return embeddingCount >= totalLabels;
        }
    }
}
