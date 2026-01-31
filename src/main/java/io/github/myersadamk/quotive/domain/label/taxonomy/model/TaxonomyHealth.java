package io.github.myersadamk.quotive.domain.label.taxonomy.model;

import java.util.List;
import lombok.Builder;

/**
 * Overall health status of the taxonomy.
 *
 * <p>Provides aggregate statistics and per-category breakdowns
 * for admin dashboards and monitoring.
 */
@Builder
public record TaxonomyHealth(
        int totalLabels, double embeddingCoverage, int suspectedDuplicates, List<CategoryStats> categories) {

    /**
     * Statistics for a single category within the taxonomy.
     */
    public record CategoryStats(String name, int labelCount, int duplicatePairs) {}
}
