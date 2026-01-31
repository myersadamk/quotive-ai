package io.github.myersadamk.quotive.api.adapter.rest.model;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Request to trigger quote normalization.
 *
 * @param limit maximum number of quotes to process
 */
@Schema(description = "Request to run quote normalization pipeline")
public record NormalizationRunRequest(
        @Schema(description = "Maximum quotes to process", example = "100", minimum = "1") @NotNull @Min(1)
                Integer limit) {

    public NormalizationRunRequest {
        if (limit == null) {
            limit = 100; // Default
        }
    }
}
