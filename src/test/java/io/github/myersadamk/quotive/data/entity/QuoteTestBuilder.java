package io.github.myersadamk.quotive.data.entity;

import io.github.myersadamk.quotive.domain.quote.model.Quote;

/**
 * Test builder for Quote domain data.
 * Provides only business fields - database generates metadata (id, timestamps).
 *
 * <p>Returns builders from {@link ImmutableQuote#builder()} as Quote.Builder.
 */
public final class QuoteTestBuilder {
    private QuoteTestBuilder() {}

    public static Quote.Builder aQuote() {
        return Quote.builder().text("Test quote text").authorName("Test Author").lang("en");
    }

    public static Quote.Builder aQuoteByRumi() {
        return Quote.builder()
                .text("What you seek is seeking you.")
                .authorName("Rumi")
                .lang("en");
    }

    public static Quote.Builder aQuoteWithSource() {
        return Quote.builder()
                .text("Act as if what you do makes a difference. It does.")
                .authorName("William James")
                .sourceTitle("The Principles of Psychology")
                .sourceYear(1890)
                .lang("en");
    }
}
