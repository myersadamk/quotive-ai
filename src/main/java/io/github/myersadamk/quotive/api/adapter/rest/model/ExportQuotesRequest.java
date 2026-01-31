package io.github.myersadamk.quotive.api.adapter.rest.model;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import java.util.List;
import java.util.Set;
import lombok.Builder;

/**
 * Request body for filtered quote bundle export.
 *
 * @param maxCharacterCount exclude quotes with text longer than this
 * @param includePillars pillars to include; quotes must have labels in ALL; output filtered to these
 * @param excludeLabels exclude quotes with these specific labels
 */
@Builder
@Schema(description = "Quote bundle export request with filtering options")
public record ExportQuotesRequest(
        @Schema(description = "Maximum quote text length in characters", example = "280") @Positive
                Integer maxCharacterCount,
        @Schema(
                        description = "Pillars to include. Quotes must have at least one label in EACH pillar. "
                                + "Output filtered to only these pillars. Empty = all pillars.",
                        example = "[\"mood\", \"tone\", \"topic\"]")
                List<String> includePillars,
        @Schema(description = "Exclude quotes with these specific labels") @Valid List<LabelExclusion> excludeLabels) {

    public ExportQuotesRequest {
        if (includePillars == null) includePillars = List.of();
        if (excludeLabels == null) excludeLabels = List.of();
    }

    public Set<String> includePillarsSet() {
        return Set.copyOf(includePillars);
    }

    public boolean hasIncludePillars() {
        return !includePillars.isEmpty();
    }

    /**
     * Label exclusion rule. Excludes quotes with matching labels.
     *
     * @param pillar pillar name (e.g., "domain", "topic")
     * @param labels specific labels to exclude (without pillar prefix)
     */
    @Schema(description = "Exclude quotes with specific labels in a pillar")
    public record LabelExclusion(
            @Schema(description = "Pillar name", example = "domain") @NotBlank String pillar,
            @Schema(description = "Labels to exclude (without pillar prefix)", example = "[\"literature\", \"poetry\"]")
                    @NotEmpty
                    List<String> labels) {

        public LabelExclusion {
            if (labels == null) labels = List.of();
        }

        public List<String> fullKeys() {
            return labels.stream().map(l -> pillar + "." + l).toList();
        }
    }
}
