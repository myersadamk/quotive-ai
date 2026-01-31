package io.github.myersadamk.quotive.data.repository;

import static io.github.myersadamk.quotive.domain.data.jooq.tables.LabelSubstitution.LABEL_SUBSTITUTION;
import static org.jooq.impl.DSL.currentOffsetDateTime;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

/**
 * Repository for label substitution cache.
 *
 * <p>Caches mappings from non-canonical LLM outputs to canonical labels to avoid
 * redundant embedding lookups. For example, if the LLM suggests "ecstatic" and we
 * find "happy" is the nearest canonical label, we cache that mapping.
 *
 * <p>The cache tracks hit counts and last access times for analytics and eviction.
 */
@Repository
public class LabelSubstitutionRepository {

    private final DSLContext dsl;

    public LabelSubstitutionRepository(DSLContext dsl) {
        this.dsl = dsl;
    }

    /**
     * Look up a cached substitution.
     *
     * @param pillar the pillar name
     * @param original the original (non-canonical) value
     * @return the cached substitution if present
     */
    public Optional<CachedSubstitution> find(String pillar, String original) {
        return dsl.select(LABEL_SUBSTITUTION.CANONICAL, LABEL_SUBSTITUTION.SIMILARITY, LABEL_SUBSTITUTION.HIT_COUNT)
                .from(LABEL_SUBSTITUTION)
                .where(LABEL_SUBSTITUTION.PILLAR.eq(pillar).and(LABEL_SUBSTITUTION.ORIGINAL.eq(original)))
                .fetchOptional(r -> new CachedSubstitution(
                        original,
                        r.get(LABEL_SUBSTITUTION.CANONICAL),
                        r.get(LABEL_SUBSTITUTION.SIMILARITY),
                        r.get(LABEL_SUBSTITUTION.HIT_COUNT)));
    }

    /**
     * Record a cache hit, incrementing hit count and updating last access time.
     *
     * @param pillar the pillar name
     * @param original the original value
     */
    public void recordHit(String pillar, String original) {
        dsl.update(LABEL_SUBSTITUTION)
                .set(LABEL_SUBSTITUTION.HIT_COUNT, LABEL_SUBSTITUTION.HIT_COUNT.plus(1))
                .set(LABEL_SUBSTITUTION.LAST_HIT_AT, currentOffsetDateTime())
                .where(LABEL_SUBSTITUTION.PILLAR.eq(pillar).and(LABEL_SUBSTITUTION.ORIGINAL.eq(original)))
                .execute();
    }

    /**
     * Cache a new substitution mapping.
     *
     * @param pillar the pillar name
     * @param original the original (non-canonical) value
     * @param canonical the canonical value to substitute
     * @param similarity the similarity score that triggered the substitution
     */
    public void save(String pillar, String original, String canonical, double similarity) {
        dsl.insertInto(LABEL_SUBSTITUTION)
                .set(LABEL_SUBSTITUTION.PILLAR, pillar)
                .set(LABEL_SUBSTITUTION.ORIGINAL, original)
                .set(LABEL_SUBSTITUTION.CANONICAL, canonical)
                .set(LABEL_SUBSTITUTION.SIMILARITY, similarity)
                .onConflict(LABEL_SUBSTITUTION.PILLAR, LABEL_SUBSTITUTION.ORIGINAL)
                .doUpdate()
                .set(LABEL_SUBSTITUTION.CANONICAL, canonical)
                .set(LABEL_SUBSTITUTION.SIMILARITY, similarity)
                .set(LABEL_SUBSTITUTION.HIT_COUNT, LABEL_SUBSTITUTION.HIT_COUNT.plus(1))
                .set(LABEL_SUBSTITUTION.LAST_HIT_AT, currentOffsetDateTime())
                .execute();
    }

    /**
     * Get top substitutions by hit count for a pillar.
     * Useful for analytics - shows which LLM outputs need normalization most.
     *
     * @param pillar the pillar name
     * @param limit max results
     * @return top substitutions ordered by hit count
     */
    public List<CachedSubstitution> findTopByHitCount(String pillar, int limit) {
        return dsl.select(
                        LABEL_SUBSTITUTION.ORIGINAL,
                        LABEL_SUBSTITUTION.CANONICAL,
                        LABEL_SUBSTITUTION.SIMILARITY,
                        LABEL_SUBSTITUTION.HIT_COUNT)
                .from(LABEL_SUBSTITUTION)
                .where(LABEL_SUBSTITUTION.PILLAR.eq(pillar))
                .orderBy(LABEL_SUBSTITUTION.HIT_COUNT.desc())
                .limit(limit)
                .fetch(r -> new CachedSubstitution(
                        r.get(LABEL_SUBSTITUTION.ORIGINAL),
                        r.get(LABEL_SUBSTITUTION.CANONICAL),
                        r.get(LABEL_SUBSTITUTION.SIMILARITY),
                        r.get(LABEL_SUBSTITUTION.HIT_COUNT)));
    }

    /**
     * Get all substitutions for a pillar.
     *
     * @param pillar the pillar name
     * @return all cached substitutions
     */
    public List<CachedSubstitution> findByPillar(String pillar) {
        return dsl.select(
                        LABEL_SUBSTITUTION.ORIGINAL,
                        LABEL_SUBSTITUTION.CANONICAL,
                        LABEL_SUBSTITUTION.SIMILARITY,
                        LABEL_SUBSTITUTION.HIT_COUNT)
                .from(LABEL_SUBSTITUTION)
                .where(LABEL_SUBSTITUTION.PILLAR.eq(pillar))
                .orderBy(LABEL_SUBSTITUTION.ORIGINAL)
                .fetch(r -> new CachedSubstitution(
                        r.get(LABEL_SUBSTITUTION.ORIGINAL),
                        r.get(LABEL_SUBSTITUTION.CANONICAL),
                        r.get(LABEL_SUBSTITUTION.SIMILARITY),
                        r.get(LABEL_SUBSTITUTION.HIT_COUNT)));
    }

    /**
     * Evict stale cache entries not accessed since the given instant.
     *
     * @param notAccessedSince evict entries with last_hit_at before this
     * @return number of entries evicted
     */
    public int evictStale(Instant notAccessedSince) {
        var threshold = OffsetDateTime.ofInstant(notAccessedSince, ZoneOffset.UTC);
        return dsl.deleteFrom(LABEL_SUBSTITUTION)
                .where(LABEL_SUBSTITUTION.LAST_HIT_AT.lt(threshold))
                .execute();
    }

    /**
     * Delete all cache entries - for testing.
     */
    public void deleteAll() {
        dsl.deleteFrom(LABEL_SUBSTITUTION).execute();
    }

    /**
     * A cached substitution mapping.
     *
     * @param original the original (non-canonical) value
     * @param canonical the canonical value to substitute
     * @param similarity the similarity score when cached
     * @param hitCount number of times this substitution was used
     */
    public record CachedSubstitution(String original, String canonical, double similarity, int hitCount) {}
}
