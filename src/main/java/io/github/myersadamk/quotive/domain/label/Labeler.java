package io.github.myersadamk.quotive.domain.label;

import static net.logstash.logback.argument.StructuredArguments.keyValue;

import io.github.myersadamk.quotive.config.LabelingConfig;
import io.github.myersadamk.quotive.config.TaxonomyConfig;
import io.github.myersadamk.quotive.domain.label.filter.FilterContext;
import io.github.myersadamk.quotive.domain.label.filter.LabelResponseFilter.FilterResult;
import io.github.myersadamk.quotive.domain.label.filter.LabelResponseFilterPipeline;
import io.github.myersadamk.quotive.domain.label.prompt.PillarPromptStrategy;
import io.github.myersadamk.quotive.domain.label.prompt.PillarPromptStrategyFactory;
import io.github.myersadamk.quotive.domain.label.taxonomy.RuntimeTaxonomy;
import io.github.myersadamk.quotive.domain.quote.QuoteLabelingService;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.stereotype.Service;

/**
 * Labels a single quote for a single pillar.
 *
 * <p>This is the atomic unit of labeling: one quote, one pillar, one result.
 * The {@link QuoteLabelingService} orchestrates multiple requests in parallel.
 *
 * <p><strong>Responsibilities:</strong>
 * <ul>
 *   <li>Build prompt for the pillar</li>
 *   <li>Call LLM with timeout</li>
 *   <li>Run filter chain to validate/transform response</li>
 *   <li>Return result (no persistence)</li>
 * </ul>
 *
 * <p><strong>Not responsible for:</strong>
 * <ul>
 *   <li>Persistence (handled by {@link QuoteLabelingService})</li>
 *   <li>Orchestration across pillars (handled by {@link QuoteLabelingService})</li>
 *   <li>Finding quotes to label (handled by {@link QuoteLabelingService})</li>
 * </ul>
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class Labeler {

    private final PillarPromptStrategyFactory strategyFactory;
    private final ChatModel chatModel;
    private final LabelResponseFilterPipeline labelResponseFilterPipeline;
    private final LabelingConfig labelingConfig;
    private final TaxonomyConfig taxonomyConfig;
    private final RuntimeTaxonomy runtimeTaxonomy;
    private final MeterRegistry meterRegistry;

    /**
     * Label a quote for a specific pillar.
     *
     * @param request the labeling request (quote + pillar)
     * @return the labeling result (success or failure)
     */
    public LabelingResult label(LabelingRequest request) {
        String pillar = request.pillar();
        Quote quote = request.quote().data();
        UUID quoteId = request.quote().id();
        Timer.Sample sample = Timer.start(meterRegistry);

        try {
            PillarPromptStrategy strategy = strategyFactory.create(pillar);
            String promptText = strategy.buildPrompt(quote);
            String rawResponse = callLlm(promptText);
            String normalizedResponse = rawResponse.trim().toLowerCase();

            log.debug(
                    "LLM response for pillar",
                    keyValue("pillar", pillar),
                    keyValue("quoteId", quoteId),
                    keyValue("rawResponse", rawResponse));

            var pillarConfig = taxonomyConfig.getPillar(pillar);
            var ctx = new FilterContext(quoteId, pillar, pillarConfig, runtimeTaxonomy);
            FilterResult filterResult = labelResponseFilterPipeline.run(normalizedResponse, ctx);

            String finalValue =
                    switch (filterResult) {
                        case FilterResult.Accept a -> a.value();
                        case FilterResult.Substitute s -> s.canonical();
                        case FilterResult.Defer d -> "unknown"; // No filter could handle it
                        case FilterResult.Reject r -> "unknown"; // Definitively rejected
                    };

            boolean isNewLabel = !runtimeTaxonomy.isValidValue(pillar, finalValue);

            recordSuccess(sample, pillar);
            return LabelingResult.success(quoteId, pillar, finalValue, isNewLabel, rawResponse);

        } catch (Exception e) {
            log.error("Labeling failed", keyValue("pillar", pillar), keyValue("quoteId", quoteId), e);
            recordError(sample, pillar);
            return LabelingResult.failure(quoteId, pillar, e.getMessage());
        }
    }

    private String callLlm(String promptText) {
        return CompletableFuture.supplyAsync(() -> chatModel
                        .call(new Prompt(promptText))
                        .getResult()
                        .getOutput()
                        .getText())
                .orTimeout(labelingConfig.timeoutSeconds(), TimeUnit.SECONDS)
                .join();
    }

    private void recordSuccess(Timer.Sample sample, String pillar) {
        sample.stop(Timer.builder("quote.labeling.pillar.duration")
                .tag("pillar", pillar)
                .tag("status", "success")
                .register(meterRegistry));
    }

    private void recordError(Timer.Sample sample, String pillar) {
        sample.stop(Timer.builder("quote.labeling.pillar.duration")
                .tag("pillar", pillar)
                .tag("status", "error")
                .register(meterRegistry));
        meterRegistry.counter("quote.labeling.pillar.error", "pillar", pillar).increment();
    }
}
