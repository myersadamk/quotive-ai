package io.github.myersadamk.quotive.data.repository;

import static io.github.myersadamk.quotive.domain.data.jooq.tables.Author.AUTHOR;
import static io.github.myersadamk.quotive.domain.data.jooq.tables.QuoteAuthor.QUOTE_AUTHOR;
import static org.jooq.impl.DSL.lower;
import static org.jooq.impl.DSL.trim;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.domain.data.jooq.tables.records.AuthorRecord;
import io.github.myersadamk.quotive.domain.quote.model.Author;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

/**
 * jOOQ implementation of AuthorRepository using DSLContext for type-safe SQL.
 *
 * <p>Handles author deduplication using normalized names (lowercase + trim)
 * while preserving original casing in storage.
 */
@Slf4j
@Repository
public class AuthorRepository {

    private final DSLContext dsl;

    public AuthorRepository(DSLContext dsl) {
        this.dsl = dsl;
    }

    /**
     * Find author by ID.
     */
    public Optional<Entity<UUID, Author>> findById(UUID id) {
        return dsl.selectFrom(AUTHOR).where(AUTHOR.ID.eq(id)).fetchOptional(this::toEntity);
    }

    /**
     * Find author by name (case-insensitive, trimmed).
     *
     * @param name author name to search for
     * @return author entity if found
     */
    public Optional<Entity<UUID, Author>> findByName(String name) {
        String normalized = normalizeName(name);
        return dsl.selectFrom(AUTHOR)
                .where(lower(trim(AUTHOR.NAME)).eq(normalized))
                .fetchOptional(this::toEntity);
    }

    /**
     * Find or create an author by name.
     * Uses normalized (lowercase + trim) matching for deduplication.
     *
     * @param name author name
     * @return existing or newly created author entity
     */
    public Entity<UUID, Author> findOrCreate(String name) {
        return findByName(name).orElseGet(() -> save(Author.builder().name(name).build()));
    }

    /**
     * Find or create an author with full metadata.
     *
     * @param author author data including optional bio, birthYear, deathYear
     * @return existing or newly created author entity
     */
    public Entity<UUID, Author> findOrCreate(Author author) {
        return findByName(author.name()).orElseGet(() -> save(author));
    }

    /**
     * Save a new author or update existing on name conflict.
     *
     * @param author author data
     * @return complete Entity with database-generated metadata
     */
    public Entity<UUID, Author> save(Author author) {
        var record = dsl.insertInto(AUTHOR)
                .set(AUTHOR.NAME, author.name())
                .set(AUTHOR.BIO, author.bio())
                .set(AUTHOR.BIRTH_YEAR, author.birthYear())
                .set(AUTHOR.DEATH_YEAR, author.deathYear())
                .onConflict(AUTHOR.NAME)
                .doUpdate()
                .set(AUTHOR.BIO, author.bio())
                .set(AUTHOR.BIRTH_YEAR, author.birthYear())
                .set(AUTHOR.DEATH_YEAR, author.deathYear())
                .returning()
                .fetchOne();

        return toEntity(record);
    }

    /**
     * Link a quote to an author in the junction table.
     * Idempotent - does nothing if link already exists.
     *
     * @param quoteId quote UUID
     * @param authorId author UUID
     */
    public void linkQuoteToAuthor(UUID quoteId, UUID authorId) {
        dsl.insertInto(QUOTE_AUTHOR)
                .set(QUOTE_AUTHOR.QUOTE_ID, quoteId)
                .set(QUOTE_AUTHOR.AUTHOR_ID, authorId)
                .onConflict(QUOTE_AUTHOR.QUOTE_ID, QUOTE_AUTHOR.AUTHOR_ID)
                .doNothing()
                .execute();
    }

    /**
     * Batch load authors by IDs.
     * Returns results in the same order as input IDs, with null for missing authors.
     *
     * @param ids list of author UUIDs
     * @return list of author entities (null for missing IDs)
     */
    public List<Entity<UUID, Author>> findByIds(List<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }

        var results = dsl.selectFrom(AUTHOR).where(AUTHOR.ID.in(ids)).fetch(this::toEntity);

        // Create a map for O(1) lookup
        var resultMap = new HashMap<UUID, Entity<UUID, Author>>();
        for (Entity<UUID, Author> entity : results) {
            resultMap.put(entity.id(), entity);
        }

        // Return in the same order as input IDs, null for missing
        return ids.stream().map(resultMap::get).toList();
    }

    /**
     * Find authors for a list of quote IDs.
     * Returns a map of quote ID to list of author entities.
     *
     * @param quoteIds list of quote UUIDs
     * @return map of quote ID to author entities
     */
    public Map<UUID, List<Entity<UUID, Author>>> findAuthorsByQuoteIds(List<UUID> quoteIds) {
        if (quoteIds.isEmpty()) {
            return Map.of();
        }

        var results = dsl.select(QUOTE_AUTHOR.QUOTE_ID, AUTHOR.asterisk())
                .from(QUOTE_AUTHOR)
                .innerJoin(AUTHOR)
                .on(QUOTE_AUTHOR.AUTHOR_ID.eq(AUTHOR.ID))
                .where(QUOTE_AUTHOR.QUOTE_ID.in(quoteIds))
                .fetch();

        var map = new HashMap<UUID, List<Entity<UUID, Author>>>();
        for (var record : results) {
            UUID quoteId = record.get(QUOTE_AUTHOR.QUOTE_ID);
            AuthorRecord authorRecord = record.into(AUTHOR);
            Entity<UUID, Author> authorEntity = toEntity(authorRecord);

            map.computeIfAbsent(quoteId, k -> new java.util.ArrayList<>()).add(authorEntity);
        }

        return map;
    }

    /**
     * Get all authors.
     */
    public List<Entity<UUID, Author>> findAll() {
        return dsl.selectFrom(AUTHOR).orderBy(AUTHOR.NAME).fetch(this::toEntity);
    }

    /**
     * Count all authors.
     */
    public long count() {
        Long result = dsl.selectCount().from(AUTHOR).fetchOne(0, Long.class);
        return result != null ? result : 0L;
    }

    /**
     * Delete all authors - for test cleanup only.
     */
    public void deleteAll() {
        dsl.deleteFrom(AUTHOR).execute();
    }

    private Entity<UUID, Author> toEntity(AuthorRecord record) {
        var data = Author.builder()
                .name(record.getName())
                .bio(record.getBio())
                .birthYear(record.getBirthYear())
                .deathYear(record.getDeathYear())
                .build();

        var metadata = EntityMetadata.builder()
                .createdAt(record.getCreatedAt().toInstant())
                .updatedAt(record.getUpdatedAt().toInstant())
                .isActive(record.getIsActive())
                .build();

        return new Entity<>(record.getId(), data, metadata);
    }

    private String normalizeName(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }
}
