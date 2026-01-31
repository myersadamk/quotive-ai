package io.github.myersadamk.quotive.data.repository;

import static io.github.myersadamk.quotive.domain.data.jooq.tables.QuoteLabel.QUOTE_LABEL;

import io.github.myersadamk.quotive.data.entity.PersistedQuoteAndLabelEdge;
import io.github.myersadamk.quotive.domain.data.jooq.tables.records.QuoteLabelRecord;
import io.github.myersadamk.quotive.domain.quote.model.QuoteAndLabelEdge;
import java.util.List;
import java.util.UUID;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

/**
 * jOOQ implementation of LabelAssessmentRepository for QuoteLabel link operations.
 */
@Repository
public class LabelAssessmentRepository {

    private final DSLContext dsl;

    public LabelAssessmentRepository(DSLContext dsl) {
        this.dsl = dsl;
    }

    /**
     * Link a quote to a label with LLM provenance metadata.
     * Business provides link data, database generates createdAt timestamp.
     *
     * @param content quote-label link data with provenance
     * @return number of rows affected
     */
    public int save(QuoteAndLabelEdge content) {
        return dsl.insertInto(QUOTE_LABEL)
                .set(QUOTE_LABEL.QUOTE_ID, content.quoteId())
                .set(QUOTE_LABEL.LABEL_ID, content.labelId())
                .set(QUOTE_LABEL.MODEL_NAME, content.modelName())
                .set(QUOTE_LABEL.MODEL_VERSION, content.modelVersion())
                .set(QUOTE_LABEL.CONFIDENCE, content.confidence())
                .set(QUOTE_LABEL.RATIONALE, content.rationale())
                .onConflict(
                        QUOTE_LABEL.QUOTE_ID, QUOTE_LABEL.LABEL_ID, QUOTE_LABEL.MODEL_NAME, QUOTE_LABEL.MODEL_VERSION)
                .doNothing()
                .execute();
    }

    public List<PersistedQuoteAndLabelEdge> findByQuoteId(UUID quoteId) {
        return dsl.selectFrom(QUOTE_LABEL)
                .where(QUOTE_LABEL.QUOTE_ID.eq(quoteId))
                .orderBy(QUOTE_LABEL.CREATED_AT.desc())
                .fetch(this::toPersistedEdge);
    }

    /**
     * Delete all quote-label links - for test cleanup only.
     */
    public void deleteAll() {
        dsl.deleteFrom(QUOTE_LABEL).execute();
    }

    private PersistedQuoteAndLabelEdge toPersistedEdge(QuoteLabelRecord record) {
        return PersistedQuoteAndLabelEdge.builder()
                .quoteId(record.getQuoteId())
                .labelId(record.getLabelId())
                .modelName(record.getModelName())
                .modelVersion(record.getModelVersion())
                .confidence(record.getConfidence())
                .rationale(record.getRationale())
                .createdAt(record.getCreatedAt().toInstant())
                .build();
    }
}
