package io.github.myersadamk.quotive.domain.quote.normalize;

import java.math.BigDecimal;
import java.util.List;
import lombok.Builder;
import org.springframework.lang.Nullable;

/**
 * A normalization to be applied to a quote.
 *
 * @param normalizedText the corrected text
 * @param changes human-readable descriptions of what changed
 * @param confidence confidence score (null for rule-based = implicit 1.0)
 * @param filterName simple class name of the filter that generated this correction
 */
@Builder
public record Normalization(
        String normalizedText, List<String> changes, @Nullable BigDecimal confidence, String filterName) {

    public Normalization {
        if (changes == null) changes = List.of();
    }
}
