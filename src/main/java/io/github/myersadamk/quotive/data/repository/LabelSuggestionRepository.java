package io.github.myersadamk.quotive.data.repository;

import static io.github.myersadamk.quotive.domain.data.jooq.tables.LabelSuggestion.LABEL_SUGGESTION;

import io.github.myersadamk.quotive.domain.data.jooq.tables.records.LabelSuggestionRecord;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

/**
 * Repository for label_suggestion audit table.
 *
 * <p>Records auto-accepted taxonomy suggestions for analysis and lineage tracking.
 */
@Repository
public class LabelSuggestionRepository {

    private final DSLContext dsl;

    public LabelSuggestionRepository(DSLContext dsl) {
        this.dsl = dsl;
    }

    /**
     * Save a taxonomy suggestion to the audit log.
     *
     * @param quoteId the quote that triggered the suggestion
     * @param pillar the pillar name
     * @param suggestedValue the value suggested by the LLM
     * @return the saved suggestion with generated ID and timestamp
     */
    public LabelSuggestion save(UUID quoteId, String pillar, String suggestedValue) {
        var record = dsl.insertInto(LABEL_SUGGESTION)
                .set(LABEL_SUGGESTION.QUOTE_ID, quoteId)
                .set(LABEL_SUGGESTION.PILLAR, pillar)
                .set(LABEL_SUGGESTION.SUGGESTED_VALUE, suggestedValue)
                .returning()
                .fetchOne();

        return toModel(record);
    }

    /**
     * Find all suggestions for a given pillar.
     *
     * @param pillar the pillar name
     * @return list of suggestions ordered by created_at desc
     */
    public List<LabelSuggestion> findByPillar(String pillar) {
        return dsl.selectFrom(LABEL_SUGGESTION)
                .where(LABEL_SUGGESTION.PILLAR.eq(pillar))
                .orderBy(LABEL_SUGGESTION.CREATED_AT.desc())
                .fetch(this::toModel);
    }

    /**
     * Count occurrences of a specific suggested value for a pillar.
     *
     * @param pillar the pillar name
     * @param suggestedValue the value to count
     * @return number of times this value was suggested
     */
    public long countByPillarAndValue(String pillar, String suggestedValue) {
        return dsl.selectCount()
                .from(LABEL_SUGGESTION)
                .where(LABEL_SUGGESTION.PILLAR.eq(pillar))
                .and(LABEL_SUGGESTION.SUGGESTED_VALUE.eq(suggestedValue))
                .fetchOne(0, long.class);
    }

    private LabelSuggestion toModel(LabelSuggestionRecord record) {
        return new LabelSuggestion(
                record.getId(),
                record.getQuoteId(),
                record.getPillar(),
                record.getSuggestedValue(),
                record.getCreatedAt().toInstant());
    }

    /**
     * Audit record for an auto-accepted taxonomy suggestion.
     */
    public record LabelSuggestion(UUID id, UUID quoteId, String pillar, String suggestedValue, Instant createdAt) {}
}
