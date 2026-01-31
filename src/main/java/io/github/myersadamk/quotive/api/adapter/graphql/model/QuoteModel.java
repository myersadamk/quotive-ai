package io.github.myersadamk.quotive.api.adapter.graphql.model;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import java.util.UUID;
import org.springframework.lang.Nullable;

/**
 * GraphQL response wrapper for Quote.
 * Wraps Entity&lt;UUID, Quote&gt; and exposes only GraphQL schema fields.
 *
 * <p>This thin wrapper provides a clean boundary between domain entities
 * and GraphQL responses, ensuring only schema-defined fields are exposed.
 *
 * @param id unique identifier as String
 * @param text quote text
 * @param authorName author's name
 * @param source source title (book, speech, etc.)
 * @param sourceYear year of source publication
 */
public record QuoteModel(
        String id, String text, String authorName, @Nullable String source, @Nullable Integer sourceYear) {

    /**
     * Create from domain Entity.
     */
    public static QuoteModel fromEntity(Entity<UUID, Quote> entity) {
        Quote quote = entity.data();
        return new QuoteModel(
                entity.id().toString(), quote.text(), quote.authorName(), quote.sourceTitle(), quote.sourceYear());
    }
}
