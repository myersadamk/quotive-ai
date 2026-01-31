package io.github.myersadamk.quotive.domain.label.prompt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import io.github.myersadamk.quotive.config.TaxonomyConfig;
import io.github.myersadamk.quotive.domain.label.taxonomy.RuntimeTaxonomy;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GrowableVocabularyPromptStrategyTest {

    @Mock
    RuntimeTaxonomy runtimeTaxonomy;

    @Mock
    TaxonomyConfig.PillarConfig pillarConfig;

    GrowableVocabularyPromptStrategy strategy;

    @BeforeEach
    void setUp() {
        strategy = new GrowableVocabularyPromptStrategy("topic", runtimeTaxonomy, pillarConfig);
    }

    @Test
    void shouldReturnPillarName() {
        assertThat(strategy.pillar()).isEqualTo("topic");
    }

    @Test
    void shouldBuildPromptAllowingNewValues() {
        // Given
        when(pillarConfig.displayName()).thenReturn("Topic");
        when(runtimeTaxonomy.getAllowedValues("topic")).thenReturn(Set.of("love", "wisdom", "courage"));

        Quote quote = Quote.builder()
                .text("Harmony comes from balance.")
                .authorName("Lao Tzu")
                .build();

        // When
        String prompt = strategy.buildPrompt(quote);

        // Then
        assertThat(prompt).contains("Classify this quote's topic");
        assertThat(prompt).contains("Harmony comes from balance.");
        assertThat(prompt).contains("Lao Tzu");
        assertThat(prompt).containsAnyOf("love", "wisdom", "courage");
        // Key difference: allows suggesting new values
        assertThat(prompt).containsIgnoringCase("suggest a new");
    }
}
