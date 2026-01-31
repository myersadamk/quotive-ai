package io.github.myersadamk.quotive.domain.label;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.myersadamk.quotive.config.TaxonomyConfig;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.data.repository.LabelRepository;
import io.github.myersadamk.quotive.domain.label.model.Label;
import io.github.myersadamk.quotive.domain.label.taxonomy.RuntimeTaxonomy;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LabelSeederTest {

    @Mock
    LabelRepository labelRepository;

    @Mock
    RuntimeTaxonomy runtimeTaxonomy;

    @Captor
    ArgumentCaptor<Label> labelCaptor;

    TaxonomyConfig taxonomyConfig;
    LabelSeeder labelSeeder;

    @BeforeEach
    void setUp() {
        Map<String, TaxonomyConfig.PillarConfig> pillars = new LinkedHashMap<>();
        pillars.put(
                "mood",
                new TaxonomyConfig.PillarConfig(
                        "Mood", "Emotional state", null, null, List.of("calm", "energetic", "unknown")));
        pillars.put(
                "tone",
                new TaxonomyConfig.PillarConfig("Tone", "Voice style", null, null, List.of("serious", "unknown")));

        taxonomyConfig = new TaxonomyConfig("v1.0", "Test taxonomy", null, pillars);
        labelSeeder = new LabelSeeder(taxonomyConfig, labelRepository, runtimeTaxonomy);
    }

    Entity<UUID, Label> createLabelEntity(String key, String category) {
        var label =
                Label.builder().key(key).displayName("Test").category(category).build();
        var metadata = new EntityMetadata(Instant.now(), Instant.now(), true);
        return new Entity<>(UUID.randomUUID(), label, metadata);
    }

    @Nested
    class WhenNoLabelsExist {

        @Test
        void shouldSeedAllLabelsFromTaxonomy() {
            // Given - no labels exist
            when(labelRepository.count()).thenReturn(0L).thenReturn(5L);
            when(labelRepository.findByKeyAndCategory(any(), any())).thenReturn(Optional.empty());
            when(labelRepository.save(any())).thenAnswer(inv -> {
                Label label = inv.getArgument(0);
                return createLabelEntity(label.key(), label.category());
            });

            // When
            labelSeeder.seedLabels();

            // Then - should save all 5 labels (3 mood + 2 tone)
            verify(labelRepository, times(5)).save(labelCaptor.capture());

            List<String> savedKeys =
                    labelCaptor.getAllValues().stream().map(Label::key).toList();

            assertThat(savedKeys)
                    .containsExactlyInAnyOrder(
                            "mood.calm", "mood.energetic", "mood.unknown", "tone.serious", "tone.unknown");
        }

        @Test
        void shouldCapitalizeDisplayNames() {
            // Given
            when(labelRepository.count()).thenReturn(0L);
            when(labelRepository.findByKeyAndCategory(any(), any())).thenReturn(Optional.empty());
            when(labelRepository.save(any())).thenAnswer(inv -> {
                Label label = inv.getArgument(0);
                return createLabelEntity(label.key(), label.category());
            });

            // When
            labelSeeder.seedLabels();

            // Then
            verify(labelRepository)
                    .save(argThat(label -> label.key().equals("mood.calm")
                            && label.displayName().equals("Calm")));
            verify(labelRepository)
                    .save(argThat(label -> label.key().equals("mood.energetic")
                            && label.displayName().equals("Energetic")));
        }
    }

    @Nested
    class WhenSomeLabelsExist {

        @Test
        void shouldOnlySeedMissingLabels() {
            // Given - some labels exist
            when(labelRepository.count()).thenReturn(2L).thenReturn(5L);
            when(labelRepository.findByKeyAndCategory("mood.calm", "mood"))
                    .thenReturn(Optional.of(createLabelEntity("mood.calm", "mood")));
            when(labelRepository.findByKeyAndCategory("tone.serious", "tone"))
                    .thenReturn(Optional.of(createLabelEntity("tone.serious", "tone")));
            when(labelRepository.findByKeyAndCategory(
                            argThat(key -> !key.equals("mood.calm") && !key.equals("tone.serious")), any()))
                    .thenReturn(Optional.empty());
            when(labelRepository.save(any())).thenAnswer(inv -> {
                Label label = inv.getArgument(0);
                return createLabelEntity(label.key(), label.category());
            });

            // When
            labelSeeder.seedLabels();

            // Then - should only save missing labels (3 new ones)
            verify(labelRepository, times(3)).save(labelCaptor.capture());

            List<String> savedKeys =
                    labelCaptor.getAllValues().stream().map(Label::key).toList();

            assertThat(savedKeys).containsExactlyInAnyOrder("mood.energetic", "mood.unknown", "tone.unknown");
        }
    }

    @Nested
    class WhenAllLabelsExist {

        @Test
        void shouldNotSaveAnyLabels() {
            // Given - all labels exist
            when(labelRepository.count()).thenReturn(5L);
            when(labelRepository.findByKeyAndCategory(any(), any()))
                    .thenAnswer(inv -> Optional.of(createLabelEntity(inv.getArgument(0), inv.getArgument(1))));

            // When
            labelSeeder.seedLabels();

            // Then - should not save any labels
            verify(labelRepository, never()).save(any());
        }
    }

    @Nested
    class RuntimeTaxonomyRefresh {

        @Test
        void shouldRefreshRuntimeTaxonomyAfterSeeding() {
            // Given - all labels exist (no actual seeding needed)
            when(labelRepository.count()).thenReturn(5L);
            when(labelRepository.findByKeyAndCategory(any(), any()))
                    .thenAnswer(inv -> Optional.of(createLabelEntity(inv.getArgument(0), inv.getArgument(1))));

            // When
            labelSeeder.seedLabels();

            // Then - should refresh taxonomy to pick up any seeded values
            verify(runtimeTaxonomy).refresh();
        }

        @Test
        void shouldRefreshRuntimeTaxonomyEvenWhenLabelsSeeded() {
            // Given - no labels exist, will seed all
            when(labelRepository.count()).thenReturn(0L).thenReturn(5L);
            when(labelRepository.findByKeyAndCategory(any(), any())).thenReturn(Optional.empty());
            when(labelRepository.save(any())).thenAnswer(inv -> {
                Label label = inv.getArgument(0);
                return createLabelEntity(label.key(), label.category());
            });

            // When
            labelSeeder.seedLabels();

            // Then - should refresh taxonomy after seeding new labels
            verify(runtimeTaxonomy).refresh();
        }
    }
}
