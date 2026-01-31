package io.github.myersadamk.quotive.domain.label.taxonomy.model;

import io.github.myersadamk.quotive.domain.label.taxonomy.DuplicateConfidence;
import io.github.myersadamk.quotive.domain.label.taxonomy.DuplicateIssueType;
import java.util.UUID;
import lombok.Builder;
import org.springframework.lang.Nullable;

/**
 * A pair of labels identified as potential duplicates.
 *
 * <p>Exposes domain concepts (confidence, issue type, suggested canonical)
 * rather than implementation details (raw similarity scores, thresholds).
 */
@Builder
public record DuplicatePair(
        LabelSummary label1,
        LabelSummary label2,
        DuplicateIssueType issueType,
        DuplicateConfidence likelihood,
        int quotesImpacted,
        @Nullable LabelSummary suggestedCanonical) {

    /**
     * Minimal label information for display in duplicate pairs.
     */
    public record LabelSummary(UUID id, String displayName, String category) {}
}
