package io.github.myersadamk.quotive.domain.label.taxonomy.model;

import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

/**
 * Result of a label merge operation.
 *
 * <p>Records the outcome of merging a duplicate label into a canonical label,
 * including how many quotes were reassigned.
 */
@Builder
public record MergeResult(
        UUID canonicalId,
        String canonicalDisplayName,
        UUID duplicateId,
        String duplicateDisplayName,
        int quotesReassigned,
        Instant mergedAt) {

    /**
     * Create a result for a successful merge.
     */
    public static MergeResult success(
            UUID canonicalId,
            String canonicalDisplayName,
            UUID duplicateId,
            String duplicateDisplayName,
            int quotesReassigned,
            Instant mergedAt) {
        return MergeResult.builder()
                .canonicalId(canonicalId)
                .canonicalDisplayName(canonicalDisplayName)
                .duplicateId(duplicateId)
                .duplicateDisplayName(duplicateDisplayName)
                .quotesReassigned(quotesReassigned)
                .mergedAt(mergedAt)
                .build();
    }
}
