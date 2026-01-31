package io.github.myersadamk.quotive.domain.label.prompt;

import io.github.myersadamk.quotive.config.TaxonomyConfig;
import io.github.myersadamk.quotive.domain.label.taxonomy.RuntimeTaxonomy;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Factory for creating pillar-specific prompt strategies.
 */
@Component
@RequiredArgsConstructor
public class PillarPromptStrategyFactory {

    private final RuntimeTaxonomy runtimeTaxonomy;
    private final TaxonomyConfig taxonomyConfig;

    /**
     * Create a prompt strategy for the given pillar.
     *
     * @param pillar the pillar name
     * @return appropriate strategy based on pillar configuration
     */
    public PillarPromptStrategy create(String pillar) {
        var config = taxonomyConfig.getPillar(pillar);

        if (config.isGrowable()) {
            return new GrowableVocabularyPromptStrategy(pillar, runtimeTaxonomy, config);
        }
        return new FixedVocabularyPromptStrategy(pillar, runtimeTaxonomy, config);
    }
}
