package io.github.myersadamk.quotive.domain.quote.normalize.repository;

import static io.github.myersadamk.quotive.domain.data.jooq.tables.QuoteNormalization.QUOTE_NORMALIZATION;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.domain.data.jooq.tables.records.QuoteNormalizationRecord;
import io.github.myersadamk.quotive.domain.quote.normalize.NormalizationStatus;
import io.github.myersadamk.quotive.domain.quote.normalize.model.NormalizedQuote;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jooq.DSLContext;
import org.jooq.JSONB;
import org.springframework.stereotype.Repository;

/**
 * Repository for normalized quotes.
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class NormalizationRepository {

    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() {};

    private final DSLContext dsl;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    /**
     * Save a new normalization record.
     */
    public Entity<UUID, NormalizedQuote> save(NormalizedQuote data) {
        var changesJson = toJsonb(data.changes());

        var record = dsl.insertInto(QUOTE_NORMALIZATION)
                .set(QUOTE_NORMALIZATION.RUN_ID, data.runId())
                .set(QUOTE_NORMALIZATION.QUOTE_ID, data.quoteId())
                .set(QUOTE_NORMALIZATION.ORIGINAL_TEXT, data.originalText())
                .set(QUOTE_NORMALIZATION.CORRECTED_TEXT, data.normalizedText())
                .set(QUOTE_NORMALIZATION.CHANGES, changesJson)
                .set(QUOTE_NORMALIZATION.CONFIDENCE, data.confidence())
                .set(QUOTE_NORMALIZATION.SOURCE, data.source())
                .set(QUOTE_NORMALIZATION.STATUS, data.status().name())
                .returning()
                .fetchOne();

        return toEntity(record);
    }

    /**
     * Find normalization by ID.
     */
    public Optional<Entity<UUID, NormalizedQuote>> findById(UUID id) {
        return dsl.selectFrom(QUOTE_NORMALIZATION)
                .where(QUOTE_NORMALIZATION.ID.eq(id))
                .fetchOptional(this::toEntity);
    }

    /**
     * Find all normalizations for a run.
     */
    public List<Entity<UUID, NormalizedQuote>> findByRunId(UUID runId) {
        return dsl.selectFrom(QUOTE_NORMALIZATION)
                .where(QUOTE_NORMALIZATION.RUN_ID.eq(runId))
                .orderBy(QUOTE_NORMALIZATION.CREATED_AT)
                .fetch(this::toEntity);
    }

    /**
     * Find all normalizations with a given status.
     */
    public List<Entity<UUID, NormalizedQuote>> findByStatus(NormalizationStatus status) {
        return dsl.selectFrom(QUOTE_NORMALIZATION)
                .where(QUOTE_NORMALIZATION.STATUS.eq(status.name()))
                .orderBy(QUOTE_NORMALIZATION.CREATED_AT)
                .fetch(this::toEntity);
    }

    /**
     * Find pending normalizations below a confidence threshold.
     */
    public List<Entity<UUID, NormalizedQuote>> findPendingBelowConfidence(BigDecimal threshold) {
        return dsl.selectFrom(QUOTE_NORMALIZATION)
                .where(QUOTE_NORMALIZATION.STATUS.eq(NormalizationStatus.PENDING.name()))
                .and(QUOTE_NORMALIZATION.CONFIDENCE.lessThan(threshold))
                .orderBy(QUOTE_NORMALIZATION.CONFIDENCE.asc())
                .fetch(this::toEntity);
    }

    /**
     * Update the status of a correction.
     */
    public void updateStatus(UUID id, NormalizationStatus status) {
        var now = OffsetDateTime.ofInstant(Instant.now(clock), ZoneOffset.UTC);

        var update = dsl.update(QUOTE_NORMALIZATION).set(QUOTE_NORMALIZATION.STATUS, status.name());

        if (status == NormalizationStatus.APPLIED || status == NormalizationStatus.REVERTED) {
            update.set(QUOTE_NORMALIZATION.APPLIED_AT, now);
        }
        if (status == NormalizationStatus.REJECTED) {
            update.set(QUOTE_NORMALIZATION.REVIEWED_AT, now);
        }

        update.where(QUOTE_NORMALIZATION.ID.eq(id)).execute();
    }

    /**
     * Bulk update status for a run.
     */
    public int bulkUpdateStatusByRun(UUID runId, NormalizationStatus fromStatus, NormalizationStatus toStatus) {
        return dsl.update(QUOTE_NORMALIZATION)
                .set(QUOTE_NORMALIZATION.STATUS, toStatus.name())
                .where(QUOTE_NORMALIZATION.RUN_ID.eq(runId))
                .and(QUOTE_NORMALIZATION.STATUS.eq(fromStatus.name()))
                .execute();
    }

    private Entity<UUID, NormalizedQuote> toEntity(QuoteNormalizationRecord record) {
        var data = NormalizedQuote.builder()
                .runId(record.getRunId())
                .quoteId(record.getQuoteId())
                .originalText(record.getOriginalText())
                .normalizedText(record.getnormalizedText())
                .changes(fromJsonb(record.getChanges()))
                .confidence(record.getConfidence())
                .source(record.getSource())
                .status(NormalizationStatus.valueOf(record.getStatus()))
                .reviewedAt(toInstant(record.getReviewedAt()))
                .appliedAt(toInstant(record.getAppliedAt()))
                .build();

        var metadata = EntityMetadata.builder()
                .createdAt(record.getCreatedAt().toInstant())
                .build();

        return new Entity<>(record.getId(), data, metadata);
    }

    private JSONB toJsonb(List<String> changes) {
        try {
            return JSONB.valueOf(objectMapper.writeValueAsString(changes));
        } catch (Exception e) {
            log.error("Failed to serialize changes", e);
            return JSONB.valueOf("[]");
        }
    }

    private List<String> fromJsonb(JSONB jsonb) {
        try {
            return objectMapper.readValue(jsonb.data(), STRING_LIST);
        } catch (Exception e) {
            log.error("Failed to deserialize changes", e);
            return List.of();
        }
    }

    private Instant toInstant(OffsetDateTime odt) {
        return odt != null ? odt.toInstant() : null;
    }
}
