package io.github.myersadamk.quotive.data.repository;

import static io.github.myersadamk.quotive.domain.data.jooq.tables.Label.LABEL;
import static io.github.myersadamk.quotive.domain.data.jooq.tables.Quote.QUOTE;
import static io.github.myersadamk.quotive.domain.data.jooq.tables.QuoteEmbedding.QUOTE_EMBEDDING;
import static io.github.myersadamk.quotive.domain.data.jooq.tables.QuoteLabel.QUOTE_LABEL;
import static org.jooq.impl.DSL.countDistinct;
import static org.jooq.impl.DSL.exists;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.length;
import static org.jooq.impl.DSL.notExists;

import io.github.myersadamk.quotive.api.adapter.rest.model.ExportQuotesRequest.LabelExclusion;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.domain.data.jooq.tables.records.QuoteRecord;
import io.github.myersadamk.quotive.domain.quote.QuoteDeduplicationService;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

/**
 * jOOQ implementation of QuoteRepository using DSLContext for type-safe SQL.
 */
@Repository
public class QuoteRepository {
    private final DSLContext dsl;
    private final QuoteDeduplicationService quoteDeduplicationService;

    public QuoteRepository(DSLContext dsl, QuoteDeduplicationService quoteDeduplicationService) {
        this.dsl = dsl;
        this.quoteDeduplicationService = quoteDeduplicationService;
    }

    public Optional<Entity<UUID, Quote>> findById(UUID id) {
        return dsl.selectFrom(QUOTE).where(QUOTE.ID.eq(id)).fetchOptional(this::toEntity);
    }

    public Optional<Entity<UUID, Quote>> findByTextSha256(String textSha256) {
        return dsl.selectFrom(QUOTE).where(QUOTE.TEXT_SHA256.eq(textSha256)).fetchOptional(this::toEntity);
    }

    public List<Entity<UUID, Quote>> findAll() {
        return findAll(1000, 0);
    }

    public List<Entity<UUID, Quote>> findAll(int limit, int offset) {
        return dsl.selectFrom(QUOTE)
                .where(QUOTE.IS_ACTIVE.eq(true))
                .orderBy(QUOTE.ID)
                .limit(limit)
                .offset(offset)
                .fetch(this::toEntity);
    }

    public long count() {
        Long result = dsl.selectCount().from(QUOTE).fetchOne(0, Long.class);
        return result != null ? result : 0L;
    }

    public long countActive() {
        Long result =
                dsl.selectCount().from(QUOTE).where(QUOTE.IS_ACTIVE.eq(true)).fetchOne(0, Long.class);
        return result != null ? result : 0L;
    }

    /**
     * Insert or update a quote.
     * Database generates id, textSha256, and timestamps.
     *
     * @param quote domain data
     * @return complete Entity<UUID, Quote> with database-generated metadata
     */
    public Entity<UUID, Quote> save(Quote quote) {
        // Use raw SQL for the SHA-256 computation to match database-side logic
        var record = dsl.insertInto(QUOTE)
                .set(QUOTE.TEXT, quote.text())
                .set(
                        QUOTE.TEXT_SHA256,
                        field("encode(digest(lower(btrim({0})), 'sha256'), 'hex')", String.class, quote.text()))
                .set(QUOTE.AUTHOR_NAME, quote.authorName())
                .set(QUOTE.SOURCE_TITLE, quote.sourceTitle())
                .set(QUOTE.SOURCE_YEAR, quote.sourceYear())
                .set(QUOTE.LANG, quote.lang())
                .onConflict(QUOTE.TEXT_SHA256)
                .doUpdate()
                .set(QUOTE.AUTHOR_NAME, quote.authorName())
                .set(QUOTE.SOURCE_TITLE, quote.sourceTitle())
                .set(QUOTE.SOURCE_YEAR, quote.sourceYear())
                .returning()
                .fetchOne();

        return toEntity(record);
    }

    /**
     * Insert multiple quotes in a single batch operation.
     * Uses ON CONFLICT DO NOTHING to skip duplicates gracefully.
     *
     * @param quotes list of quotes to insert
     * @return list of successfully inserted entities (excludes duplicates)
     */
    public List<Entity<UUID, Quote>> insertBatch(List<Quote> quotes) {
        if (quotes.isEmpty()) {
            return List.of();
        }

        var results = new ArrayList<Entity<UUID, Quote>>();
        for (Quote quote : quotes) {
            var record = dsl.insertInto(QUOTE)
                    .set(QUOTE.TEXT, quote.text())
                    .set(
                            QUOTE.TEXT_SHA256,
                            field("encode(digest(lower(btrim({0})), 'sha256'), 'hex')", String.class, quote.text()))
                    .set(QUOTE.AUTHOR_NAME, quote.authorName())
                    .set(QUOTE.SOURCE_TITLE, quote.sourceTitle())
                    .set(QUOTE.SOURCE_YEAR, quote.sourceYear())
                    .set(QUOTE.LANG, quote.lang())
                    .onConflict(QUOTE.TEXT_SHA256)
                    .doNothing()
                    .returning()
                    .fetchOne();
            // Record is null when conflict occurs - skip it
            if (record != null) {
                results.add(toEntity(record));
            }
        }
        return results;
    }

    /**
     * Find quotes by multiple SHA-256 keys.
     *
     * @param sha256s collection of SHA-256 keys
     * @return list of entities matching the keys
     */
    public List<Entity<UUID, Quote>> findByTextSha256s(Collection<String> sha256s) {
        if (sha256s.isEmpty()) {
            return List.of();
        }
        return dsl.selectFrom(QUOTE).where(QUOTE.TEXT_SHA256.in(sha256s)).fetch(this::toEntity);
    }

    /**
     * Upsert single quote with deduplication.
     *
     * @param quote quote to upsert
     * @return existing or newly inserted entity
     */
    public Entity<UUID, Quote> upsert(Quote quote) {
        var sha = quoteDeduplicationService.computeKey(quote);
        var existing = findByTextSha256(sha);
        return existing.orElseGet(() -> save(quote));
    }

    /**
     * Batch upsert quotes with deduplication.
     * Uses DeduplicationService to identify existing quotes, then batch inserts new ones.
     *
     * @param quotes list of quotes to upsert
     * @return list of all entities (existing + newly inserted), preserving input order
     */
    public List<Entity<UUID, Quote>> upsert(List<Quote> quotes) {
        if (quotes.isEmpty()) {
            return List.of();
        }

        // Dedupe within the batch: key -> quote (preserves first occurrence)
        var keyToQuote = new LinkedHashMap<String, Quote>();
        for (Quote quote : quotes) {
            keyToQuote.putIfAbsent(quoteDeduplicationService.computeKey(quote), quote);
        }

        // Find existing quotes by their SHA256 keys
        var existingByKey = findByTextSha256s(keyToQuote.keySet()).stream()
                .collect(Collectors.toMap(e -> e.data().text(), e -> e, (a, b) -> a));

        // Separate into existing and new
        var keyToEntity = new LinkedHashMap<String, Entity<UUID, Quote>>();
        var newQuotes = new ArrayList<Quote>();

        for (var entry : keyToQuote.entrySet()) {
            var key = entry.getKey();
            var quote = entry.getValue();
            var existing = existingByKey.get(quote.text());
            if (existing != null) {
                keyToEntity.put(key, existing);
            } else {
                newQuotes.add(quote);
            }
        }

        // Batch insert new quotes
        if (!newQuotes.isEmpty()) {
            var inserted = insertBatch(newQuotes);
            for (var entity : inserted) {
                var key = quoteDeduplicationService.computeKey(entity.data());
                keyToEntity.put(key, entity);
            }
        }

        // Build result list preserving input order
        var results = new ArrayList<Entity<UUID, Quote>>();
        for (Quote quote : quotes) {
            var key = quoteDeduplicationService.computeKey(quote);
            results.add(keyToEntity.get(key));
        }
        return results;
    }

    /**
     * Batch load quotes by IDs.
     * Returns results in the same order as input IDs, with null for missing quotes.
     *
     * @param ids list of quote UUIDs
     * @return list of quote entities (null for missing IDs)
     */
    public List<Entity<UUID, Quote>> findByIds(List<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }

        var results = dsl.selectFrom(QUOTE).where(QUOTE.ID.in(ids)).fetch(this::toEntity);

        // Create a map for O(1) lookup
        var resultMap = new HashMap<UUID, Entity<UUID, Quote>>();
        for (Entity<UUID, Quote> entity : results) {
            resultMap.put(entity.id(), entity);
        }

        // Return in the same order as input IDs, null for missing
        return ids.stream().map(resultMap::get).toList();
    }

    /**
     * Fetch quotes with optional filters.
     * Supports filtering by label keys (tags) and pagination.
     *
     * @param labelKeys optional list of label keys to filter by (e.g., "mood.calm", "topic.courage")
     * @param userId optional user ID for personalization (currently unused, reserved for future)
     * @param limit maximum number of results
     * @param offset starting position
     * @return list of quote entities matching filters
     */
    public List<Entity<UUID, Quote>> fetchQuotes(List<String> labelKeys, UUID userId, int limit, int offset) {
        var query = dsl.selectFrom(QUOTE).where(QUOTE.IS_ACTIVE.eq(true));

        // Add label filter if provided
        if (labelKeys != null && !labelKeys.isEmpty()) {
            var labelSubquery = dsl.select(QUOTE_LABEL.QUOTE_ID)
                    .from(QUOTE_LABEL)
                    .innerJoin(LABEL)
                    .on(QUOTE_LABEL.LABEL_ID.eq(LABEL.ID))
                    .where(LABEL.KEY.in(labelKeys))
                    .groupBy(QUOTE_LABEL.QUOTE_ID)
                    .having(countDistinct(LABEL.KEY).eq(labelKeys.size()));

            query = query.and(QUOTE.ID.in(labelSubquery));
        }

        return query.orderBy(field("RANDOM()")).limit(limit).offset(offset).fetch(this::toEntity);
    }

    /**
     * Find quotes that don't have embeddings for the specified model.
     *
     * @param modelName embedding model name
     * @param modelVersion embedding model version
     * @param limit maximum number of results
     * @return list of quotes without embeddings
     */
    public List<Entity<UUID, Quote>> findUnembeddedQuotes(String modelName, String modelVersion, int limit) {
        return dsl.selectFrom(QUOTE)
                .whereNotExists(dsl.selectOne()
                        .from(QUOTE_EMBEDDING)
                        .where(QUOTE_EMBEDDING.QUOTE_ID.eq(QUOTE.ID))
                        .and(QUOTE_EMBEDDING.MODEL_NAME.eq(modelName))
                        .and(QUOTE_EMBEDDING.MODEL_VERSION.eq(modelVersion)))
                .and(QUOTE.IS_ACTIVE.eq(true))
                .limit(limit)
                .fetch(this::toEntity);
    }

    /**
     * Find quotes that don't have any labels assigned.
     *
     * @param limit maximum number of results
     * @return list of quotes without labels
     */
    public List<Entity<UUID, Quote>> findUnlabeledQuotes(int limit) {
        return dsl.selectFrom(QUOTE)
                .whereNotExists(dsl.selectOne().from(QUOTE_LABEL).where(QUOTE_LABEL.QUOTE_ID.eq(QUOTE.ID)))
                .and(QUOTE.IS_ACTIVE.eq(true))
                .limit(limit)
                .fetch(this::toEntity);
    }

    /**
     * Find quotes missing labels for specified pillars.
     *
     * <p>A quote is returned if it lacks a label in ANY of the specified categories.
     * For example, if pillars = ["mood", "tone"], quotes missing either mood or tone
     * labels will be returned.
     *
     * @param pillars list of pillar names (label categories) to check
     * @param limit maximum number of results
     * @return list of quotes missing labels for at least one pillar
     */
    public List<Entity<UUID, Quote>> findQuotesMissingPillarLabels(List<String> pillars, int limit) {
        if (pillars.isEmpty()) {
            return List.of();
        }

        // Find quotes that don't have a label in ALL specified categories
        // We use NOT EXISTS for each pillar and OR them together
        var query = dsl.selectFrom(QUOTE).where(QUOTE.IS_ACTIVE.eq(true));

        // For each pillar, check if the quote is missing that label
        for (String pillar : pillars) {
            var missingPillarSubquery = dsl.selectOne()
                    .from(QUOTE_LABEL)
                    .innerJoin(LABEL)
                    .on(QUOTE_LABEL.LABEL_ID.eq(LABEL.ID))
                    .where(QUOTE_LABEL.QUOTE_ID.eq(QUOTE.ID))
                    .and(LABEL.CATEGORY.eq(pillar));

            query = query.andNot(org.jooq.impl.DSL.exists(missingPillarSubquery));
        }

        return query.orderBy(QUOTE.ID).limit(limit).fetch(this::toEntity);
    }

    /**
     * Find quotes that have at least one label assigned.
     *
     * @param limit maximum number of results
     * @param offset starting position for pagination
     * @return list of quotes with labels
     */
    public List<Entity<UUID, Quote>> findLabeledQuotes(int limit, int offset) {
        return dsl.selectFrom(QUOTE)
                .whereExists(dsl.selectOne().from(QUOTE_LABEL).where(QUOTE_LABEL.QUOTE_ID.eq(QUOTE.ID)))
                .and(QUOTE.IS_ACTIVE.eq(true))
                .orderBy(QUOTE.ID)
                .limit(limit)
                .offset(offset)
                .fetch(this::toEntity);
    }

    /**
     * Find labeled quotes with optional filters for bundle export.
     *
     * @param limit maximum results
     * @param offset pagination offset
     * @param maxCharacterCount exclude quotes longer than this (null = no limit)
     * @param includePillars require quotes have labels in ALL these pillars (empty = any labeled quote)
     * @param excludeLabels exclude quotes with these specific labels
     * @return filtered list of labeled quotes
     */
    public List<Entity<UUID, Quote>> findLabeledQuotesWithFilters(
            int limit,
            int offset,
            Integer maxCharacterCount,
            List<String> includePillars,
            List<LabelExclusion> excludeLabels) {

        var query = dsl.selectFrom(QUOTE).where(QUOTE.IS_ACTIVE.eq(true));

        // Character count filter
        if (maxCharacterCount != null) {
            query = query.and(length(QUOTE.TEXT).le(maxCharacterCount));
        }

        // Include pillars: quote must have ≥1 label in EACH pillar
        if (includePillars.isEmpty()) {
            // No pillars specified - require at least one label (existing behavior)
            query = query.andExists(dsl.selectOne().from(QUOTE_LABEL).where(QUOTE_LABEL.QUOTE_ID.eq(QUOTE.ID)));
        } else {
            for (var pillar : includePillars) {
                query = query.and(buildInclusionCondition(pillar));
            }
        }

        // Exclude labels: quote must NOT have any of these labels
        for (var exclusion : excludeLabels) {
            query = query.and(buildExclusionCondition(exclusion));
        }

        return query.orderBy(QUOTE.ID).limit(limit).offset(offset).fetch(this::toEntity);
    }

    private org.jooq.Condition buildInclusionCondition(String pillar) {
        return exists(dsl.selectOne()
                .from(QUOTE_LABEL)
                .innerJoin(LABEL)
                .on(QUOTE_LABEL.LABEL_ID.eq(LABEL.ID))
                .where(QUOTE_LABEL.QUOTE_ID.eq(QUOTE.ID))
                .and(LABEL.CATEGORY.eq(pillar)));
    }

    private org.jooq.Condition buildExclusionCondition(LabelExclusion exclusion) {
        return notExists(dsl.selectOne()
                .from(QUOTE_LABEL)
                .innerJoin(LABEL)
                .on(QUOTE_LABEL.LABEL_ID.eq(LABEL.ID))
                .where(QUOTE_LABEL.QUOTE_ID.eq(QUOTE.ID))
                .and(LABEL.KEY.in(exclusion.fullKeys())));
    }

    /**
     * Count quotes that have at least one label assigned.
     *
     * @return count of labeled quotes
     */
    public long countLabeledQuotes() {
        Long result = dsl.selectCount()
                .from(QUOTE)
                .whereExists(dsl.selectOne().from(QUOTE_LABEL).where(QUOTE_LABEL.QUOTE_ID.eq(QUOTE.ID)))
                .and(QUOTE.IS_ACTIVE.eq(true))
                .fetchOne(0, Long.class);
        return result != null ? result : 0L;
    }

    /**
     * Delete all quotes - for test cleanup only.
     */
    public void deleteAll() {
        dsl.deleteFrom(QUOTE).execute();
    }

    /**
     * Update the author_name field for a quote.
     * Used by sanitization to set the extracted author (or NULL if no author identified).
     *
     * @param quoteId the quote ID
     * @param authorName the new author name (nullable - set to null for quotes with no identifiable author)
     */
    public void updateAuthorName(UUID quoteId, String authorName) {
        dsl.update(QUOTE)
                .set(QUOTE.AUTHOR_NAME, authorName)
                .where(QUOTE.ID.eq(quoteId))
                .execute();
    }

    /**
     * Update quote text and recompute TEXT_SHA256.
     *
     * @param quoteId the quote ID
     * @param text the new quote text
     */
    public void updateText(UUID quoteId, String text) {
        dsl.update(QUOTE)
                .set(QUOTE.TEXT, text)
                .set(QUOTE.TEXT_SHA256, field("encode(digest(lower(btrim({0})), 'sha256'), 'hex')", String.class, text))
                .where(QUOTE.ID.eq(quoteId))
                .execute();
    }

    /**
     * Find MVP-ready quotes: active with non-null author_name.
     *
     * @param limit maximum number of results
     * @param offset starting position for pagination
     * @return list of MVP-ready quote entities
     */
    public List<Entity<UUID, Quote>> findMvpReady(int limit, int offset) {
        return dsl.selectFrom(QUOTE)
                .where(QUOTE.IS_ACTIVE.eq(true))
                .and(QUOTE.AUTHOR_NAME.isNotNull())
                .orderBy(QUOTE.ID)
                .limit(limit)
                .offset(offset)
                .fetch(this::toEntity);
    }

    private Entity<UUID, Quote> toEntity(QuoteRecord record) {
        var data = Quote.builder()
                .text(record.getText())
                .authorName(record.getAuthorName())
                .sourceTitle(record.getSourceTitle())
                .sourceYear(record.getSourceYear())
                .lang(record.getLang())
                .build();

        var metadata = new EntityMetadata(
                record.getCreatedAt().toInstant(), record.getUpdatedAt().toInstant(), record.getIsActive());

        return new Entity<>(record.getId(), data, metadata);
    }
}
