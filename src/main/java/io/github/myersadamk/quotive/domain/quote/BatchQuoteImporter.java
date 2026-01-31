package io.github.myersadamk.quotive.domain.quote;

import static net.logstash.logback.argument.StructuredArguments.keyValue;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.parse.MultipartCsvParser;
import io.github.myersadamk.quotive.data.repository.AuthorRepository;
import io.github.myersadamk.quotive.data.repository.QuoteRepository;
import io.github.myersadamk.quotive.domain.quote.model.Author;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/**
 * Service that handles batch imports from external sources (e.g. CSV uploads).
 * This keeps controller code free of repository details and allows reusing import logic in scheduled tasks.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BatchQuoteImporter {

    private final QuoteRepository quoteRepository;
    private final AuthorRepository authorRepository;
    private final MultipartCsvParser multipartCsvParser;

    /**
     * Import quotes from a multipart CSV and persist them using repository upsert semantics.
     * Also creates and links author records based on author names in the CSV.
     */
    public Result importFromMultipartCsv(MultipartFile file) {
        var quotes = multipartCsvParser.parse(file);
        var entities = quoteRepository.upsert(quotes);

        int inserted = entities.size();
        int failed = Math.max(0, quotes.size() - inserted);

        // Create and link authors
        var authorStats = createAndLinkAuthors(entities);

        log.info(
                "CSV import finished: {}, {}, {}, {}",
                keyValue("inserted", inserted),
                keyValue("failed", failed),
                keyValue("authorsCreated", authorStats.authorsCreated()),
                keyValue("authorsLinked", authorStats.authorsLinked()));

        return new Result(inserted, failed, authorStats.authorsCreated(), authorStats.authorsLinked());
    }

    /**
     * Create and link authors for imported quotes.
     * Creates basic author records with just the name.
     * Future: Provider-based enrichment using metadata keys like wikipedia_url.
     */
    private AuthorStats createAndLinkAuthors(List<Entity<UUID, Quote>> quoteEntities) {
        Map<String, Entity<UUID, Author>> authorCache = new HashMap<>();
        int authorsCreated = 0;
        int authorsLinked = 0;

        for (Entity<UUID, Quote> quoteEntity : quoteEntities) {
            Quote quote = quoteEntity.data();
            String authorName = quote.authorName();

            if (authorName == null || authorName.trim().isEmpty()) {
                continue;
            }

            Entity<UUID, Author> authorEntity = authorCache.get(authorName);
            boolean isNew = false;

            if (authorEntity == null) {
                // Find or create basic author record
                var existingAuthor = authorRepository.findByName(authorName);
                if (existingAuthor.isPresent()) {
                    authorEntity = existingAuthor.get();
                } else {
                    // Create minimal author - enrichment handled by providers later
                    Author authorData = Author.builder().name(authorName).build();
                    authorEntity = authorRepository.save(authorData);
                    authorsCreated++;
                    isNew = true;
                }

                authorCache.put(authorName, authorEntity);

                log.debug(
                        "Author {}: {}, {}",
                        isNew ? "created" : "found",
                        keyValue("authorId", authorEntity.id()),
                        keyValue("authorName", authorName));
            }

            // Link quote to author
            authorRepository.linkQuoteToAuthor(quoteEntity.id(), authorEntity.id());
            authorsLinked++;
        }

        return new AuthorStats(authorsCreated, authorsLinked);
    }

    private record AuthorStats(int authorsCreated, int authorsLinked) {}

    public record Result(int inserted, int failed, int authorsCreated, int authorsLinked, String error) {
        public Result(int inserted, int failed, int authorsCreated, int authorsLinked) {
            this(inserted, failed, authorsCreated, authorsLinked, null);
        }

        public static Result failure(String errorMessage) {
            return new Result(0, 0, 0, 0, errorMessage);
        }
    }
}
