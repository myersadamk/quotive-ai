package io.github.myersadamk.quotive.api.adapter.graphql.model;

import java.time.Instant;
import java.util.UUID;

/**
 * GraphQL response model for user feedback.
 */
public record FeedbackModel(String quoteId, String reaction, String createdAt) {

    public static FeedbackModel of(UUID quoteId, String reaction, Instant createdAt) {
        return new FeedbackModel(quoteId.toString(), reaction, createdAt.toString());
    }
}
