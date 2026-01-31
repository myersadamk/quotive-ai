package io.github.myersadamk.quotive.domain.label.filter;

import io.github.myersadamk.quotive.config.TaxonomyConfig;
import io.github.myersadamk.quotive.domain.label.taxonomy.RuntimeTaxonomy;
import java.util.UUID;

/**
 * Context passed through the filter chain for a single label response.
 */
public record FilterContext(
        UUID quoteId, String pillar, TaxonomyConfig.PillarConfig pillarConfig, RuntimeTaxonomy runtimeTaxonomy) {}
