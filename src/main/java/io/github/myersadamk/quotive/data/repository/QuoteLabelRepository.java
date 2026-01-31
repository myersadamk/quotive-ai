package io.github.myersadamk.quotive.data.repository;

import static io.github.myersadamk.quotive.domain.data.jooq.tables.QuoteLabel.QUOTE_LABEL;

import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

/**
 * Repository for bulk quote-label operations needed for label merge functionality.
 *
 * <p>Provides bulk operations on the quote_label join table:
 * <ul>
 *   <li>Reassigning quotes from one label to another</li>
 *   <li>Deleting all associations for a label</li>
 *   <li>Counting associations for analytics</li>
 * </ul>
 *
 * <p>For creating individual quote-label links with provenance metadata,
 * see {@link LabelAssessmentRepository}.
 */
@Slf4j
@Repository
public class QuoteLabelRepository {

    private final DSLContext dsl;

    public QuoteLabelRepository(DSLContext dsl) {
        this.dsl = dsl;
    }

    /**
     * Reassign quotes from one label to another.
     *
     * <p>Copies quote-label associations from the source label to the target label,
     * skipping any quotes that already have the target label to avoid duplicates.
     *
     * <p>Note: This does NOT delete the original associations - call
     * {@link #deleteByLabelId(UUID)} after if needed.
     *
     * @param fromLabelId source label (duplicate being merged)
     * @param toLabelId target label (canonical label)
     * @return number of quotes reassigned
     */
    public int reassignQuotes(UUID fromLabelId, UUID toLabelId) {
        // INSERT INTO quote_label (quote_id, label_id, model_name, model_version, confidence, rationale, created_at)
        // SELECT ql.quote_id, :toLabelId, ql.model_name, ql.model_version, ql.confidence, ql.rationale, ql.created_at
        // FROM quote_label ql
        // WHERE ql.label_id = :fromLabelId
        //   AND NOT EXISTS (
        //     SELECT 1 FROM quote_label ql2
        //     WHERE ql2.quote_id = ql.quote_id AND ql2.label_id = :toLabelId
        //   )
        // ON CONFLICT DO NOTHING;

        var source = QUOTE_LABEL.as("source");
        var existing = QUOTE_LABEL.as("existing");

        return dsl.insertInto(
                        QUOTE_LABEL,
                        QUOTE_LABEL.QUOTE_ID,
                        QUOTE_LABEL.LABEL_ID,
                        QUOTE_LABEL.MODEL_NAME,
                        QUOTE_LABEL.MODEL_VERSION,
                        QUOTE_LABEL.CONFIDENCE,
                        QUOTE_LABEL.RATIONALE,
                        QUOTE_LABEL.CREATED_AT)
                .select(dsl.select(
                                source.QUOTE_ID,
                                org.jooq.impl.DSL.val(toLabelId),
                                source.MODEL_NAME,
                                source.MODEL_VERSION,
                                source.CONFIDENCE,
                                source.RATIONALE,
                                source.CREATED_AT)
                        .from(source)
                        .where(source.LABEL_ID.eq(fromLabelId))
                        .andNotExists(dsl.selectOne()
                                .from(existing)
                                .where(existing.QUOTE_ID.eq(source.QUOTE_ID).and(existing.LABEL_ID.eq(toLabelId)))))
                .onConflictDoNothing()
                .execute();
    }

    /**
     * Delete all quote-label associations for a label.
     *
     * <p>Used after reassigning quotes to remove the old associations
     * before deleting the label itself.
     *
     * @param labelId the label to remove associations for
     * @return number of associations deleted
     */
    public int deleteByLabelId(UUID labelId) {
        return dsl.deleteFrom(QUOTE_LABEL)
                .where(QUOTE_LABEL.LABEL_ID.eq(labelId))
                .execute();
    }

    /**
     * Count quote associations for a label.
     *
     * <p>Used for analytics and to report quotes impacted by merge operations.
     *
     * @param labelId the label to count associations for
     * @return number of quotes associated with this label
     */
    public long countByLabelId(UUID labelId) {
        return dsl.selectCount()
                .from(QUOTE_LABEL)
                .where(QUOTE_LABEL.LABEL_ID.eq(labelId))
                .fetchOne(0, Long.class);
    }
}
