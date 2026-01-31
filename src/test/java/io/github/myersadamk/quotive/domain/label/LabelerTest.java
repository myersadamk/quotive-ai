package io.github.myersadamk.quotive.domain.label;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.myersadamk.quotive.config.LabelingConfig;
import io.github.myersadamk.quotive.config.TaxonomyConfig;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.domain.label.filter.FilterContext;
import io.github.myersadamk.quotive.domain.label.filter.LabelResponseFilter.FilterResult;
import io.github.myersadamk.quotive.domain.label.filter.LabelResponseFilterPipeline;
import io.github.myersadamk.quotive.domain.label.prompt.PillarPromptStrategy;
import io.github.myersadamk.quotive.domain.label.prompt.PillarPromptStrategyFactory;
import io.github.myersadamk.quotive.domain.label.taxonomy.RuntimeTaxonomy;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

@ExtendWith(MockitoExtension.class)
class LabelerTest {

    static final UUID QUOTE_ID = UUID.randomUUID();
    static final String PILLAR = "mood";
    static final Quote QUOTE =
            Quote.builder().text("Test quote").authorName("Author").build();

    @Mock
    PillarPromptStrategyFactory strategyFactory;

    @Mock
    PillarPromptStrategy promptStrategy;

    @Mock
    ChatModel chatModel;

    @Mock
    LabelResponseFilterPipeline labelResponseFilterPipeline;

    @Mock
    LabelingConfig labelingConfig;

    @Mock
    TaxonomyConfig taxonomyConfig;

    @Mock
    TaxonomyConfig.PillarConfig pillarConfig;

    @Mock
    RuntimeTaxonomy runtimeTaxonomy;

    @Mock
    ChatResponse chatResponse;

    @Mock
    Generation generation;

    @Mock
    org.springframework.ai.chat.messages.AssistantMessage assistantMessage;

    @Captor
    ArgumentCaptor<FilterContext> filterContextCaptor;

    MeterRegistry meterRegistry = new SimpleMeterRegistry();

    Labeler quoteLabeler;

    @BeforeEach
    void setUp() {
        quoteLabeler = new Labeler(
                strategyFactory,
                chatModel,
                labelResponseFilterPipeline,
                labelingConfig,
                taxonomyConfig,
                runtimeTaxonomy,
                meterRegistry);
    }

    LabelingRequest createRequest() {
        var metadata = EntityMetadata.builder().build();
        return new LabelingRequest(new Entity<>(QUOTE_ID, QUOTE, metadata), PILLAR);
    }

    void setupSuccessfulLlmCall(String response) {
        when(strategyFactory.create(PILLAR)).thenReturn(promptStrategy);
        when(promptStrategy.buildPrompt(QUOTE)).thenReturn("prompt text");
        when(labelingConfig.timeoutSeconds()).thenReturn(30);
        when(chatModel.call(any(Prompt.class))).thenReturn(chatResponse);
        when(chatResponse.getResult()).thenReturn(generation);
        when(generation.getOutput()).thenReturn(assistantMessage);
        when(assistantMessage.getText()).thenReturn(response);
        when(taxonomyConfig.getPillar(PILLAR)).thenReturn(pillarConfig);
    }

    @Nested
    class WhenLlmReturnsValidValue {

        @Test
        void shouldReturnSuccessWithAcceptedValue() {
            // Given
            setupSuccessfulLlmCall("calm");
            when(labelResponseFilterPipeline.run(eq("calm"), any(FilterContext.class)))
                    .thenReturn(new FilterResult.Accept("calm"));
            when(runtimeTaxonomy.isValidValue(PILLAR, "calm")).thenReturn(true);

            // When
            LabelingResult result = quoteLabeler.label(createRequest());

            // Then
            assertThat(result.isSuccess()).isTrue();
            assertThat(result.quoteId()).isEqualTo(QUOTE_ID);
            assertThat(result.pillar()).isEqualTo(PILLAR);
            assertThat(result.value()).isEqualTo("calm");
            assertThat(result.isNewLabel()).isFalse();
            assertThat(result.rationale()).isEqualTo("calm");
        }

        @Test
        void shouldCaptureRawLlmResponseAsRationale() {
            // Given - LLM returns a sentence explaining the choice
            String llmResponse = "I classify this as calm because it expresses tranquility";
            setupSuccessfulLlmCall(llmResponse);
            when(labelResponseFilterPipeline.run(any(), any(FilterContext.class)))
                    .thenReturn(new FilterResult.Accept("calm"));
            when(runtimeTaxonomy.isValidValue(PILLAR, "calm")).thenReturn(true);

            // When
            LabelingResult result = quoteLabeler.label(createRequest());

            // Then - rationale contains the full raw response
            assertThat(result.rationale()).isEqualTo(llmResponse);
        }

        @Test
        void shouldIndicateNewLabelWhenValueNotInTaxonomy() {
            // Given
            setupSuccessfulLlmCall("serene");
            when(labelResponseFilterPipeline.run(eq("serene"), any(FilterContext.class)))
                    .thenReturn(new FilterResult.Accept("serene"));
            when(runtimeTaxonomy.isValidValue(PILLAR, "serene")).thenReturn(false);

            // When
            LabelingResult result = quoteLabeler.label(createRequest());

            // Then
            assertThat(result.isSuccess()).isTrue();
            assertThat(result.value()).isEqualTo("serene");
            assertThat(result.isNewLabel()).isTrue();
        }

        @Test
        void shouldNormalizeResponseBeforeFiltering() {
            // Given
            setupSuccessfulLlmCall("  CALM  ");
            when(labelResponseFilterPipeline.run(eq("calm"), any(FilterContext.class)))
                    .thenReturn(new FilterResult.Accept("calm"));
            when(runtimeTaxonomy.isValidValue(PILLAR, "calm")).thenReturn(true);

            // When
            quoteLabeler.label(createRequest());

            // Then - verify filter received normalized value
            verify(labelResponseFilterPipeline).run(eq("calm"), any(FilterContext.class));
        }
    }

    @Nested
    class WhenFilterSubstitutesValue {

        @Test
        void shouldUseSubstitutedCanonicalValue() {
            // Given
            setupSuccessfulLlmCall("peaceful");
            when(labelResponseFilterPipeline.run(eq("peaceful"), any(FilterContext.class)))
                    .thenReturn(new FilterResult.Substitute("peaceful", "calm"));
            when(runtimeTaxonomy.isValidValue(PILLAR, "calm")).thenReturn(true);

            // When
            LabelingResult result = quoteLabeler.label(createRequest());

            // Then
            assertThat(result.isSuccess()).isTrue();
            assertThat(result.value()).isEqualTo("calm");
        }
    }

    @Nested
    class WhenFilterRejectsValue {

        @Test
        void shouldFallbackToUnknown() {
            // Given
            setupSuccessfulLlmCall("invalid_garbage");
            when(labelResponseFilterPipeline.run(eq("invalid_garbage"), any(FilterContext.class)))
                    .thenReturn(new FilterResult.Reject("not a valid mood"));
            when(runtimeTaxonomy.isValidValue(PILLAR, "unknown")).thenReturn(true);

            // When
            LabelingResult result = quoteLabeler.label(createRequest());

            // Then
            assertThat(result.isSuccess()).isTrue();
            assertThat(result.value()).isEqualTo("unknown");
        }
    }

    @Nested
    class WhenLlmCallFails {

        @Test
        void shouldReturnFailureResult() {
            // Given
            when(strategyFactory.create(PILLAR)).thenReturn(promptStrategy);
            when(promptStrategy.buildPrompt(QUOTE)).thenReturn("prompt text");
            when(labelingConfig.timeoutSeconds()).thenReturn(30);
            when(chatModel.call(any(Prompt.class))).thenThrow(new RuntimeException("Connection refused"));

            // When
            LabelingResult result = quoteLabeler.label(createRequest());

            // Then
            assertThat(result.isSuccess()).isFalse();
            assertThat(result.quoteId()).isEqualTo(QUOTE_ID);
            assertThat(result.pillar()).isEqualTo(PILLAR);
            assertThat(result.error()).contains("Connection refused");
        }
    }

    @Nested
    class FilterContextPassing {

        @Test
        void shouldPassCorrectContextToFilterChain() {
            // Given
            setupSuccessfulLlmCall("calm");
            when(labelResponseFilterPipeline.run(any(), filterContextCaptor.capture()))
                    .thenReturn(new FilterResult.Accept("calm"));
            when(runtimeTaxonomy.isValidValue(PILLAR, "calm")).thenReturn(true);

            // When
            quoteLabeler.label(createRequest());

            // Then
            FilterContext ctx = filterContextCaptor.getValue();
            assertThat(ctx.quoteId()).isEqualTo(QUOTE_ID);
            assertThat(ctx.pillar()).isEqualTo(PILLAR);
            assertThat(ctx.pillarConfig()).isEqualTo(pillarConfig);
            assertThat(ctx.runtimeTaxonomy()).isEqualTo(runtimeTaxonomy);
        }
    }
}
