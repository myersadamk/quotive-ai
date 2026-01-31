package io.github.myersadamk.quotive.domain.label.taxonomy;

import io.github.myersadamk.quotive.data.repository.LabelEmbeddingRepository.SimilarPair;
import io.github.myersadamk.quotive.data.repository.QuoteLabelRepository;
import io.github.myersadamk.quotive.domain.label.taxonomy.model.DuplicatePair;
import io.github.myersadamk.quotive.domain.label.taxonomy.model.DuplicatePair.LabelSummary;
import io.github.myersadamk.quotive.domain.label.taxonomy.model.MergeResult;
import io.github.myersadamk.quotive.domain.label.taxonomy.model.TaxonomyHealth;
import io.github.myersadamk.quotive.domain.label.taxonomy.model.TaxonomyHealth.CategoryStats;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Domain translation layer for taxonomy administration.
 *
 * <p>Maps implementation details (similarity thresholds, raw scores) to
 * domain concepts (confidence levels, issue types) for stable API contracts.
 *
 * <p>This service:
 * <ul>
 *   <li>Translates confidence levels to/from similarity thresholds</li>
 *   <li>Classifies issue types from pair characteristics</li>
 *   <li>Aggregates health statistics across categories</li>
 *   <li>Delegates merge operations to LabelMergeService</li>
 * </ul>
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class TaxonomyService {

    private final LabelEmbeddingService labelEmbeddingService;
    private final LabelMergeService labelMergeService;
    private final RuntimeTaxonomy runtimeTaxonomy;
    private final QuoteLabelRepository quoteLabelRepository;

    /**
     * Get duplicate pairs for a category at or above a confidence level.
     *
     * @param category the category to analyze (e.g., "topic", "mood")
     * @param minConfidence minimum confidence level for pairs to include
     * @return list of duplicate pairs with domain-level metadata
     */
    public List<DuplicatePair> getDuplicatePairs(String category, DuplicateConfidence minConfidence) {
        double threshold = minConfidence.minimumThreshold();
        var rawPairs = labelEmbeddingService.findSimilarPairs(category, threshold);

        return rawPairs.stream()
                .map(raw -> translateToDomainPair(raw, category))
                .toList();
    }

    /**
     * Get overall taxonomy health statistics.
     *
     * @return health stats including totals and per-category breakdowns
     */
    public TaxonomyHealth getTaxonomyHealth() {
        var pillars = runtimeTaxonomy.getSeedConfig().pillarNames();

        int totalLabels = 0;
        long totalEmbeddings = 0;
        int totalDuplicates = 0;
        var categoryStats = new java.util.ArrayList<CategoryStats>();

        for (String pillar : pillars) {
            var stats = labelEmbeddingService.getPillarStats(pillar);
            var duplicates = labelEmbeddingService.findSimilarPairs(pillar, DuplicateConfidence.LOW.minimumThreshold());

            totalLabels += stats.totalLabels();
            totalEmbeddings += stats.embeddingCount();
            totalDuplicates += duplicates.size();

            categoryStats.add(new CategoryStats(pillar, stats.totalLabels(), duplicates.size()));
        }

        double embeddingCoverage = totalLabels > 0 ? (100.0 * totalEmbeddings / totalLabels) : 100.0;

        return TaxonomyHealth.builder()
                .totalLabels(totalLabels)
                .embeddingCoverage(embeddingCoverage)
                .suspectedDuplicates(totalDuplicates)
                .categories(categoryStats)
                .build();
    }

    /**
     * Merge a duplicate label into a canonical label.
     *
     * @param duplicateId the label to be merged (will be deleted)
     * @param canonicalId the label to merge into (will receive quotes)
     * @return merge result with statistics
     */
    public MergeResult mergeLabels(UUID duplicateId, UUID canonicalId) {
        return labelMergeService.merge(duplicateId, canonicalId);
    }

    private DuplicatePair translateToDomainPair(SimilarPair raw, String category) {
        var label1 = new LabelSummary(raw.labelId1(), raw.value1(), category);
        var label2 = new LabelSummary(raw.labelId2(), raw.value2(), category);

        var issueType = classifyIssueType(raw.value1(), raw.value2());
        var likelihood = DuplicateConfidence.fromSimilarity(raw.similarity());

        long quotes1 = quoteLabelRepository.countByLabelId(raw.labelId1());
        long quotes2 = quoteLabelRepository.countByLabelId(raw.labelId2());
        int quotesImpacted = (int) (quotes1 + quotes2);

        var suggestedCanonical = suggestCanonical(label1, label2, raw.value1(), raw.value2());

        return DuplicatePair.builder()
                .label1(label1)
                .label2(label2)
                .issueType(issueType)
                .likelihood(likelihood)
                .quotesImpacted(quotesImpacted)
                .suggestedCanonical(suggestedCanonical)
                .build();
    }

    /**
     * Classify the type of duplication based on string characteristics.
     */
    DuplicateIssueType classifyIssueType(String value1, String value2) {
        // Sort by length to ensure consistent comparison
        String shorter = value1.length() <= value2.length() ? value1 : value2;
        String longer = value1.length() <= value2.length() ? value2 : value1;

        // Check for singular/plural (shorter + "s" = longer)
        if (longer.equals(shorter + "s") || longer.equals(shorter + "es")) {
            return DuplicateIssueType.SINGULAR_PLURAL;
        }

        // Check for common derivational patterns
        if (isDerivationalPair(shorter, longer)) {
            return DuplicateIssueType.DERIVATIONAL;
        }

        // Check for abbreviation (one is much shorter)
        if (shorter.length() <= 4 && longer.length() >= shorter.length() * 2) {
            if (longer.toLowerCase().startsWith(shorter.toLowerCase())) {
                return DuplicateIssueType.ABBREVIATION;
            }
        }

        // Check for regional spelling (Theater/Theatre)
        if (isRegionalSpellingPair(value1, value2)) {
            return DuplicateIssueType.REGIONAL_SPELLING;
        }

        // Check for informal variation
        if (isInformalPair(value1, value2)) {
            return DuplicateIssueType.INFORMAL;
        }

        // Default: semantic similarity
        return DuplicateIssueType.SEMANTIC;
    }

    private boolean isDerivationalPair(String shorter, String longer) {
        // Common derivational suffixes
        String[] suffixes = {"ing", "tion", "ity", "ness", "ment", "ance", "ence", "ous", "al", "ly", "er", "ist"};

        for (String suffix : suffixes) {
            if (longer.endsWith(suffix) && !shorter.endsWith(suffix)) {
                // Check if base is similar
                String base = longer.substring(0, longer.length() - suffix.length());
                if (shorter.startsWith(base) || base.startsWith(shorter.substring(0, Math.min(3, shorter.length())))) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean isRegionalSpellingPair(String v1, String v2) {
        // Common US/UK spelling pairs
        return (v1.contains("er") && v2.contains("re") && v1.replace("er", "re").equals(v2))
                || (v1.contains("re")
                        && v2.contains("er")
                        && v1.replace("re", "er").equals(v2))
                || (v1.contains("or")
                        && v2.contains("our")
                        && v1.replace("or", "our").equals(v2))
                || (v1.contains("our")
                        && v2.contains("or")
                        && v1.replace("our", "or").equals(v2));
    }

    private boolean isInformalPair(String v1, String v2) {
        // Very simple heuristic: one ends in common informal suffix
        String shorter = v1.length() <= v2.length() ? v1 : v2;
        return shorter.endsWith("s") && shorter.length() <= 5; // e.g., "Brits"
    }

    private LabelSummary suggestCanonical(LabelSummary label1, LabelSummary label2, String value1, String value2) {
        // Prefer shorter (usually base form)
        if (value1.length() < value2.length()) {
            return label1;
        } else if (value2.length() < value1.length()) {
            return label2;
        }
        // Same length: prefer first alphabetically (consistent)
        return value1.compareTo(value2) <= 0 ? label1 : label2;
    }
}
