package io.github.myersadamk.quotive.domain.label.taxonomy;

import static net.logstash.logback.argument.StructuredArguments.keyValue;

import io.github.myersadamk.quotive.data.repository.LabelRepository;
import io.github.myersadamk.quotive.data.repository.QuoteLabelRepository;
import io.github.myersadamk.quotive.domain.label.taxonomy.model.MergeResult;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Facade for label merge operations.
 *
 * <p>Orchestrates the multi-step merge process:
 * <ol>
 *   <li>Validate both labels exist</li>
 *   <li>Reassign quotes from duplicate to canonical</li>
 *   <li>Delete old quote-label associations</li>
 *   <li>Delete the duplicate label (embedding cascades via FK)</li>
 * </ol>
 *
 * <p>All operations are performed within a single transaction.
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class LabelMergeService {

    private final LabelRepository labelRepository;
    private final QuoteLabelRepository quoteLabelRepository;
    private final Clock clock;

    /**
     * Merge a duplicate label into a canonical label.
     *
     * <p>Reassigns all quotes from the duplicate to the canonical label,
     * then deletes the duplicate label. Idempotent for quotes that already
     * have the canonical label.
     *
     * @param duplicateId the label to be merged (will be deleted)
     * @param canonicalId the label to merge into (will receive quotes)
     * @return merge result with statistics
     * @throws IllegalArgumentException if duplicateId equals canonicalId
     * @throws LabelNotFoundException if either label doesn't exist
     */
    @Transactional
    public MergeResult merge(UUID duplicateId, UUID canonicalId) {
        if (duplicateId.equals(canonicalId)) {
            throw new IllegalArgumentException("Cannot merge label into itself: " + duplicateId);
        }

        // Validate both labels exist
        var duplicate =
                labelRepository.findById(duplicateId).orElseThrow(() -> new LabelNotFoundException(duplicateId));
        var canonical =
                labelRepository.findById(canonicalId).orElseThrow(() -> new LabelNotFoundException(canonicalId));

        log.info(
                "Merging labels",
                keyValue("duplicateId", duplicateId),
                keyValue("duplicateName", duplicate.data().displayName()),
                keyValue("canonicalId", canonicalId),
                keyValue("canonicalName", canonical.data().displayName()));

        // Step 1: Reassign quotes
        int reassigned = quoteLabelRepository.reassignQuotes(duplicateId, canonicalId);

        // Step 2: Delete old associations
        int deleted = quoteLabelRepository.deleteByLabelId(duplicateId);

        // Step 3: Delete duplicate label (embedding cascades via FK)
        labelRepository.deleteById(duplicateId);

        Instant mergedAt = Instant.now(clock);

        log.info(
                "Label merge complete",
                keyValue("duplicateId", duplicateId),
                keyValue("canonicalId", canonicalId),
                keyValue("quotesReassigned", reassigned),
                keyValue("associationsDeleted", deleted));

        return MergeResult.success(
                canonicalId,
                canonical.data().displayName(),
                duplicateId,
                duplicate.data().displayName(),
                reassigned,
                mergedAt);
    }
}
