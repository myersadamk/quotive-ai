package io.github.myersadamk.quotive.domain.quote.normalize;

import io.github.myersadamk.quotive.domain.quote.normalize.NormalizationFilter.FilterResult;
import java.util.ArrayList;
import java.util.List;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

/**
 * Chains correction filters together, accumulating normalizations.
 *
 * <p>Unlike the label filter chain which short-circuits on Accept,
 * this pipeline continues through all filters to accumulate multiple
 * normalizations. It only stops on Reject.
 */
@Component
@RequiredArgsConstructor
public class NormalizationPipeline {

    private final List<NormalizationFilter> filters;

    /**
     * Process a quote through all filters.
     *
     * @param context the initial context
     * @return result containing all accumulated normalizations
     */
    public PipelineResult process(NormalizationContext context) {
        var accumulated = new ArrayList<Normalization>();
        var currentContext = context;

        for (NormalizationFilter filter : filters) {
            var result = filter.evaluate(currentContext);

            switch (result) {
                case FilterResult.Accept accept -> {
                    var correction = accept.normalization();
                    accumulated.add(correction);
                    currentContext = currentContext.withCorrection(correction);
                }
                case FilterResult.Defer defer -> {
                    // Continue to next filter
                }
                case FilterResult.Reject reject -> {
                    return PipelineResult.builder()
                            .normalizations(List.copyOf(accumulated))
                            .rejected(true)
                            .rejectReason(reject.reason())
                            .originalText(context.currentText())
                            .finalText(currentContext.currentText())
                            .build();
                }
            }
        }

        return PipelineResult.builder()
                .normalizations(List.copyOf(accumulated))
                .rejected(false)
                .originalText(context.currentText())
                .finalText(currentContext.currentText())
                .build();
    }

    /**
     * Result of processing a quote through the pipeline.
     */
    @Builder
    public record PipelineResult(
            List<Normalization> normalizations,
            boolean rejected,
            @Nullable String rejectReason,
            String originalText,
            String finalText) {

        public PipelineResult {
            if (normalizations == null) normalizations = List.of();
        }
    }
}
