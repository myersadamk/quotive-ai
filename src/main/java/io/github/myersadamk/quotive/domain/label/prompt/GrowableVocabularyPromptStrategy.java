package io.github.myersadamk.quotive.domain.label.prompt;

import io.github.myersadamk.quotive.config.TaxonomyConfig;
import io.github.myersadamk.quotive.domain.label.taxonomy.RuntimeTaxonomy;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import lombok.RequiredArgsConstructor;

/**
 * Prompt strategy for pillars that can grow with new values.
 *
 * <p>Lists existing values but allows the LLM to suggest new ones
 * if none fit well.
 */
@RequiredArgsConstructor
public class GrowableVocabularyPromptStrategy implements PillarPromptStrategy {

    private final String pillar;
    private final RuntimeTaxonomy runtimeTaxonomy;
    private final TaxonomyConfig.PillarConfig pillarConfig;

    @Override
    public String buildPrompt(Quote quote) {
        var values = runtimeTaxonomy.getAllowedValues(pillar);
        String valuesStr = String.join(", ", values);

        return """
                Classify this quote's %s.

                Existing values: %s

                Quote: "%s" — %s

                Respond with a single word. Prefer an existing value if it fits well.
                If none fit, you may suggest a new lowercase single-word value.
                If truly uncertain, respond with: unknown
                """
                .formatted(pillarConfig.displayName().toLowerCase(), valuesStr, quote.text(), quote.authorName());
    }

    @Override
    public String pillar() {
        return pillar;
    }
}
