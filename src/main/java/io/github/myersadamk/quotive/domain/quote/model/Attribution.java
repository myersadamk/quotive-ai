package io.github.myersadamk.quotive.domain.quote.model;

import java.util.UUID;
import lombok.Builder;
import org.springframework.lang.Nullable;

/**
 * Result of author attribution sanitization on a quote.
 *
 * <p>Stores extracted author and source data from the original author_name value
 * before it is destructively updated on the quote.
 *
 * <p>Attribution records are only created when there is source data to preserve.
 */
@Builder
public record Attribution(UUID quoteId, @Nullable String author, @Nullable String source, String rawValue) {

    public Attribution {
        if (quoteId == null) {
            throw new IllegalArgumentException("quoteId must not be null");
        }
        if (rawValue == null || rawValue.isBlank()) {
            throw new IllegalArgumentException("rawValue must not be blank");
        }
    }

    /**
     * @return true if this attribution contains an extracted source
     */
    public boolean hasSource() {
        return source != null && !source.isBlank();
    }

    /**
     * @return true if this attribution contains an extracted author
     */
    public boolean hasAuthor() {
        return author != null && !author.isBlank();
    }
}
