package io.github.myersadamk.quotive.domain.label.prompt;

import io.github.myersadamk.quotive.config.TaxonomyConfig;
import io.github.myersadamk.quotive.domain.label.taxonomy.RuntimeTaxonomy;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import lombok.RequiredArgsConstructor;

/**
 * Prompt strategy for pillars with a fixed vocabulary.
 *
 * <p>Lists all allowed values in the prompt. The LLM must choose one.
 */
@RequiredArgsConstructor
public class FixedVocabularyPromptStrategy implements PillarPromptStrategy {

    private final String pillar;
    private final RuntimeTaxonomy runtimeTaxonomy;
    private final TaxonomyConfig.PillarConfig pillarConfig;

    @Override
    public String buildPrompt(Quote quote) {
        var values = runtimeTaxonomy.getAllowedValues(pillar);
        String valuesStr = String.join(", ", values);

        return """
                Classify this quote's %s.

                Allowed values: %s

                Quote: "%s" — %s

                Respond with a single word from the allowed values.
                If none fit, respond with: unknown
                """
                .formatted(pillarConfig.displayName().toLowerCase(), valuesStr, quote.text(), quote.authorName());
    }

    @Override
    public String pillar() {
        return pillar;
    }
}
