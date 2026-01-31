package io.github.myersadamk.quotive.domain.label.filter;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Fast-path filter: accepts values already in the taxonomy.
 *
 * <p>This is the first filter in the chain. If the value exists,
 * we accept immediately without further processing.
 */
@Component
@Order(1)
public class VocabularyValidationFilter implements LabelResponseFilter {

    @Override
    public FilterResult filter(String rawValue, FilterContext ctx) {
        if (ctx.runtimeTaxonomy().isValidValue(ctx.pillar(), rawValue)) {
            return new FilterResult.Accept(rawValue);
        }
        return new FilterResult.Defer("value '%s' not in vocabulary, deferring to next filter".formatted(rawValue));
    }
}
