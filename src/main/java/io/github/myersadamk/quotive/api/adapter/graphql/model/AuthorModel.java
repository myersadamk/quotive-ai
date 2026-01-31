package io.github.myersadamk.quotive.api.adapter.graphql.model;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.domain.quote.model.Author;
import java.util.UUID;
import org.springframework.lang.Nullable;

/**
 * GraphQL response wrapper for Author.
 * Wraps Entity&lt;UUID, Author&gt; and exposes all domain fields.
 *
 * @param id unique identifier as String
 * @param name author's full name
 * @param bio brief biography or description (nullable)
 * @param birthYear year of birth (nullable)
 * @param deathYear year of death (nullable)
 */
public record AuthorModel(
        String id, String name, @Nullable String bio, @Nullable Integer birthYear, @Nullable Integer deathYear) {

    /**
     * Create from domain Entity.
     */
    public static AuthorModel fromEntity(Entity<UUID, Author> entity) {
        Author author = entity.data();
        return new AuthorModel(
                entity.id().toString(), author.name(), author.bio(), author.birthYear(), author.deathYear());
    }
}
