package io.github.myersadamk.quotive.data.repository;

import static io.github.myersadamk.quotive.domain.data.jooq.tables.Quote.QUOTE;
import static io.github.myersadamk.quotive.domain.data.jooq.tables.QuoteAttribution.QUOTE_ATTRIBUTION;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.domain.data.jooq.tables.records.QuoteAttributionRecord;
import io.github.myersadamk.quotive.domain.quote.model.Attribution;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

/**
 * jOOQ implementation of AttributionRepository using DSLContext for type-safe SQL.
 *
 * <p>Stores attribution sanitization results - extracted source data from author_name
 * before the quote is destructively updated.
 */
@Repository
public class AttributionRepository {

    private final DSLContext dsl;

    public AttributionRepository(DSLContext dsl) {
        this.dsl = dsl;
    }

    /**
     * Save or update an attribution for a quote.
     * Uses upsert on quote_id unique constraint.
     *
     * @param attribution the attribution to save
     * @return the saved entity with database-generated ID and timestamps
     */
    public Entity<UUID, Attribution> save(Attribution attribution) {
        var record = dsl.insertInto(QUOTE_ATTRIBUTION)
                .set(QUOTE_ATTRIBUTION.QUOTE_ID, attribution.quoteId())
                .set(QUOTE_ATTRIBUTION.AUTHOR, attribution.author())
                .set(QUOTE_ATTRIBUTION.SOURCE, attribution.source())
                .set(QUOTE_ATTRIBUTION.RAW_VALUE, attribution.rawValue())
                .onConflict(QUOTE_ATTRIBUTION.QUOTE_ID)
                .doUpdate()
                .set(QUOTE_ATTRIBUTION.AUTHOR, attribution.author())
                .set(QUOTE_ATTRIBUTION.SOURCE, attribution.source())
                .set(QUOTE_ATTRIBUTION.RAW_VALUE, attribution.rawValue())
                .returning()
                .fetchOne();

        return toEntity(record);
    }

    /**
     * Save multiple attributions in batch.
     *
     * @param attributions the attributions to save
     * @return list of saved entities
     */
    public List<Entity<UUID, Attribution>> saveBatch(List<Attribution> attributions) {
        if (attributions.isEmpty()) {
            return List.of();
        }

        var results = new ArrayList<Entity<UUID, Attribution>>();
        for (Attribution attribution : attributions) {
            results.add(save(attribution));
        }
        return results;
    }

    /**
     * Find attribution by quote ID.
     *
     * @param quoteId the quote ID
     * @return the attribution entity if found
     */
    public Optional<Entity<UUID, Attribution>> findByQuoteId(UUID quoteId) {
        return dsl.selectFrom(QUOTE_ATTRIBUTION)
                .where(QUOTE_ATTRIBUTION.QUOTE_ID.eq(quoteId))
                .fetchOptional(this::toEntity);
    }

    /**
     * Find quote IDs that don't have attributions yet.
     *
     * @param limit maximum number of results
     * @return list of quote IDs without attributions
     */
    public List<UUID> findQuoteIdsWithoutAttribution(int limit) {
        return dsl.select(QUOTE.ID)
                .from(QUOTE)
                .whereNotExists(dsl.selectOne().from(QUOTE_ATTRIBUTION).where(QUOTE_ATTRIBUTION.QUOTE_ID.eq(QUOTE.ID)))
                .and(QUOTE.IS_ACTIVE.eq(true))
                .limit(limit)
                .fetch(QUOTE.ID);
    }

    /**
     * Delete all attributions - for test cleanup only.
     */
    public void deleteAll() {
        dsl.deleteFrom(QUOTE_ATTRIBUTION).execute();
    }

    private Entity<UUID, Attribution> toEntity(QuoteAttributionRecord record) {
        var data = Attribution.builder()
                .quoteId(record.getQuoteId())
                .author(record.getAuthor())
                .source(record.getSource())
                .rawValue(record.getRawValue())
                .build();

        var createdAt = record.getCreatedAt();
        var metadata = EntityMetadata.builder()
                .createdAt(createdAt != null ? createdAt.toInstant() : null)
                .updatedAt(createdAt != null ? createdAt.toInstant() : null)
                .isActive(true)
                .build();

        return new Entity<>(record.getId(), data, metadata);
    }
}
