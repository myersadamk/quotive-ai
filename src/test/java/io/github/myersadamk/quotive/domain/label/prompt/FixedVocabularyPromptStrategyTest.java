package io.github.myersadamk.quotive.domain.label.prompt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import io.github.myersadamk.quotive.config.TaxonomyConfig;
import io.github.myersadamk.quotive.domain.label.taxonomy.RuntimeTaxonomy;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FixedVocabularyPromptStrategyTest {

    @Mock
    RuntimeTaxonomy runtimeTaxonomy;

    @Mock
    TaxonomyConfig.PillarConfig pillarConfig;

    @Test
    void shouldReturnPillarName() {
        var strategy = new FixedVocabularyPromptStrategy("mood", runtimeTaxonomy, pillarConfig);

        assertThat(strategy.pillar()).isEqualTo("mood");
    }

    @Test
    void shouldBuildPromptWithQuoteAndValues() {
        // Given
        when(pillarConfig.displayName()).thenReturn("Mood");
        when(runtimeTaxonomy.getAllowedValues("mood")).thenReturn(Set.of("calm", "energetic", "hopeful"));
        var strategy = new FixedVocabularyPromptStrategy("mood", runtimeTaxonomy, pillarConfig);

        Quote quote = Quote.builder()
                .text("The only way out is through.")
                .authorName("Robert Frost")
                .build();

        // When
        String prompt = strategy.buildPrompt(quote);

        // Then
        assertThat(prompt).contains("Classify this quote's mood");
        assertThat(prompt).contains("The only way out is through.");
        assertThat(prompt).contains("Robert Frost");
        assertThat(prompt).containsAnyOf("calm", "energetic", "hopeful");
        assertThat(prompt).contains("Respond with a single word");
        assertThat(prompt).contains("unknown");
    }
}
