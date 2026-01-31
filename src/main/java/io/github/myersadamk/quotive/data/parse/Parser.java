package io.github.myersadamk.quotive.data.parse;

import io.github.myersadamk.quotive.domain.quote.model.Quote;
import java.util.List;

/**
 * Generic transformer abstraction to convert an input into a list of domain quotes.
 * Implementations may accept files, strings, streams, or custom objects.
 */
public interface Parser<T> {

    List<Quote> parse(T input);
}
