package io.github.myersadamk.quotive.data.repository;

import static io.github.myersadamk.quotive.domain.data.jooq.tables.UserFeedback.USER_FEEDBACK;

import io.github.myersadamk.quotive.domain.data.jooq.tables.records.UserFeedbackRecord;
import io.github.myersadamk.quotive.domain.user.UserFeedback;
import java.util.Optional;
import java.util.UUID;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

/**
 * Repository for user feedback on quotes.
 */
@Repository
public class UserFeedbackRepository {

    private final DSLContext dsl;

    public UserFeedbackRepository(DSLContext dsl) {
        this.dsl = dsl;
    }

    /**
     * Save or update user feedback.
     * Uses upsert (ON CONFLICT DO UPDATE) since (user_id, quote_id, event) is the primary key.
     *
     * @param feedback the feedback to save
     * @return the saved feedback with timestamp
     */
    public UserFeedback save(UserFeedback feedback) {
        var record = dsl.insertInto(USER_FEEDBACK)
                .set(USER_FEEDBACK.USER_ID, feedback.userId())
                .set(USER_FEEDBACK.QUOTE_ID, feedback.quoteId())
                .set(USER_FEEDBACK.EVENT, feedback.event())
                .set(USER_FEEDBACK.STRENGTH, feedback.strength())
                .onConflict(USER_FEEDBACK.USER_ID, USER_FEEDBACK.QUOTE_ID, USER_FEEDBACK.EVENT)
                .doUpdate()
                .set(USER_FEEDBACK.STRENGTH, feedback.strength())
                .returning()
                .fetchOne();

        return toModel(record);
    }

    /**
     * Find feedback by composite key.
     */
    public Optional<UserFeedback> find(UUID userId, UUID quoteId, String event) {
        return dsl.selectFrom(USER_FEEDBACK)
                .where(USER_FEEDBACK.USER_ID.eq(userId))
                .and(USER_FEEDBACK.QUOTE_ID.eq(quoteId))
                .and(USER_FEEDBACK.EVENT.eq(event))
                .fetchOptional(this::toModel);
    }

    private UserFeedback toModel(UserFeedbackRecord record) {
        return UserFeedback.builder()
                .userId(record.getUserId())
                .quoteId(record.getQuoteId())
                .event(record.getEvent())
                .strength(record.getStrength())
                .createdAt(record.getCreatedAt().toInstant())
                .build();
    }
}
