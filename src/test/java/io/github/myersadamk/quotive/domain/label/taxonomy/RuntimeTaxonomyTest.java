package io.github.myersadamk.quotive.domain.label.taxonomy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import io.github.myersadamk.quotive.config.TaxonomyConfig;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RuntimeTaxonomyTest {

    @Mock
    TaxonomyConfig seedConfig;

    @Mock
    DatabaseTaxonomyProvider dbProvider;

    RuntimeTaxonomy runtimeTaxonomy;

    @BeforeEach
    void setUp() {
        runtimeTaxonomy = new RuntimeTaxonomy(seedConfig, dbProvider);
    }

    @Nested
    class IsValidValue {

        @Test
        void shouldReturnTrueForValidValue() {
            when(dbProvider.loadAllowedValues()).thenReturn(Map.of("mood", Set.of("calm", "joyful")));
            runtimeTaxonomy.refresh();

            assertThat(runtimeTaxonomy.isValidValue("mood", "calm")).isTrue();
        }

        @Test
        void shouldReturnFalseForInvalidValue() {
            when(dbProvider.loadAllowedValues()).thenReturn(Map.of("mood", Set.of("calm", "joyful")));
            runtimeTaxonomy.refresh();

            assertThat(runtimeTaxonomy.isValidValue("mood", "angry")).isFalse();
        }

        @Test
        void shouldReturnFalseForUnknownPillar() {
            when(dbProvider.loadAllowedValues()).thenReturn(Map.of("mood", Set.of("calm")));
            runtimeTaxonomy.refresh();

            assertThat(runtimeTaxonomy.isValidValue("nonexistent", "value")).isFalse();
        }
    }

    @Nested
    class GetAllowedValues {

        @Test
        void shouldReturnValuesForPillar() {
            when(dbProvider.loadAllowedValues()).thenReturn(Map.of("mood", Set.of("calm", "joyful")));
            runtimeTaxonomy.refresh();

            assertThat(runtimeTaxonomy.getAllowedValues("mood")).containsExactlyInAnyOrder("calm", "joyful");
        }

        @Test
        void shouldReturnEmptySetForUnknownPillar() {
            when(dbProvider.loadAllowedValues()).thenReturn(Map.of());
            runtimeTaxonomy.refresh();

            assertThat(runtimeTaxonomy.getAllowedValues("nonexistent")).isEmpty();
        }
    }

    @Nested
    class GetPillarDisplayName {

        @Test
        void shouldReturnDisplayNameFromSeedConfig() {
            var pillarConfig = new TaxonomyConfig.PillarConfig("Mood", "Emotional state", null, null, List.of("calm"));
            when(seedConfig.getPillar("mood")).thenReturn(pillarConfig);

            assertThat(runtimeTaxonomy.getPillarDisplayName("mood")).isEqualTo("Mood");
        }

        @Test
        void shouldReturnNullForUnknownPillar() {
            when(seedConfig.getPillar("nonexistent")).thenReturn(null);

            assertThat(runtimeTaxonomy.getPillarDisplayName("nonexistent")).isNull();
        }
    }

    @Nested
    class Refresh {

        @Test
        void shouldUpdateAllowedValuesFromDatabase() {
            when(dbProvider.loadAllowedValues()).thenReturn(Map.of("mood", Set.of("calm")));
            runtimeTaxonomy.refresh();
            assertThat(runtimeTaxonomy.isValidValue("mood", "calm")).isTrue();

            // Database adds new value
            when(dbProvider.loadAllowedValues()).thenReturn(Map.of("mood", Set.of("calm", "tranquil")));
            runtimeTaxonomy.refresh();

            assertThat(runtimeTaxonomy.isValidValue("mood", "tranquil")).isTrue();
        }
    }
}
