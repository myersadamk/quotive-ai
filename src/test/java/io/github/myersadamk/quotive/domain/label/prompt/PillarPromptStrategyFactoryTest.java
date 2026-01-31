package io.github.myersadamk.quotive.domain.label.prompt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import io.github.myersadamk.quotive.config.TaxonomyConfig;
import io.github.myersadamk.quotive.domain.label.taxonomy.RuntimeTaxonomy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PillarPromptStrategyFactoryTest {

    @Mock
    RuntimeTaxonomy runtimeTaxonomy;

    @Mock
    TaxonomyConfig taxonomyConfig;

    @Mock
    TaxonomyConfig.PillarConfig moodConfig;

    @Mock
    TaxonomyConfig.PillarConfig eraConfig;

    PillarPromptStrategyFactory factory;

    @BeforeEach
    void setUp() {
        factory = new PillarPromptStrategyFactory(runtimeTaxonomy, taxonomyConfig);
    }

    @Nested
    class WhenPillarIsGrowable {

        @Test
        void shouldReturnGrowableStrategy() {
            when(taxonomyConfig.getPillar("mood")).thenReturn(moodConfig);
            when(moodConfig.isGrowable()).thenReturn(true);

            PillarPromptStrategy strategy = factory.create("mood");

            assertThat(strategy).isInstanceOf(GrowableVocabularyPromptStrategy.class);
            assertThat(strategy.pillar()).isEqualTo("mood");
        }
    }

    @Nested
    class WhenPillarIsNotGrowable {

        @Test
        void shouldReturnFixedStrategy() {
            when(taxonomyConfig.getPillar("era")).thenReturn(eraConfig);
            when(eraConfig.isGrowable()).thenReturn(false);

            PillarPromptStrategy strategy = factory.create("era");

            assertThat(strategy).isInstanceOf(FixedVocabularyPromptStrategy.class);
            assertThat(strategy.pillar()).isEqualTo("era");
        }
    }
}
