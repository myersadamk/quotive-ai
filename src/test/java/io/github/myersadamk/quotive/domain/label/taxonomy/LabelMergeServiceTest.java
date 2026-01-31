package io.github.myersadamk.quotive.domain.label.taxonomy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.data.repository.LabelRepository;
import io.github.myersadamk.quotive.data.repository.QuoteLabelRepository;
import io.github.myersadamk.quotive.domain.label.model.Label;
import io.github.myersadamk.quotive.domain.label.taxonomy.model.MergeResult;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for LabelMergeService.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("LabelMergeService")
class LabelMergeServiceTest {

    @Mock
    LabelRepository labelRepository;

    @Mock
    QuoteLabelRepository quoteLabelRepository;

    Clock clock = Clock.fixed(Instant.parse("2026-01-27T12:00:00Z"), ZoneId.of("UTC"));

    LabelMergeService mergeService;

    UUID duplicateId = UUID.randomUUID();
    UUID canonicalId = UUID.randomUUID();

    Entity<UUID, Label> duplicateLabel;
    Entity<UUID, Label> canonicalLabel;

    @BeforeEach
    void setUp() {
        mergeService = new LabelMergeService(labelRepository, quoteLabelRepository, clock);

        duplicateLabel = new Entity<>(
                duplicateId,
                Label.builder()
                        .key("mood.hopeful")
                        .displayName("Hopeful")
                        .category("mood")
                        .build(),
                new EntityMetadata(Instant.now(), Instant.now(), true));

        canonicalLabel = new Entity<>(
                canonicalId,
                Label.builder()
                        .key("mood.optimistic")
                        .displayName("Optimistic")
                        .category("mood")
                        .build(),
                new EntityMetadata(Instant.now(), Instant.now(), true));
    }

    @Nested
    @DisplayName("merge")
    class Merge {

        @Test
        @DisplayName("should reassign quotes and delete duplicate label")
        void shouldMergeSuccessfully() {
            // Given
            when(labelRepository.findById(duplicateId)).thenReturn(Optional.of(duplicateLabel));
            when(labelRepository.findById(canonicalId)).thenReturn(Optional.of(canonicalLabel));
            when(quoteLabelRepository.reassignQuotes(duplicateId, canonicalId)).thenReturn(5);
            when(quoteLabelRepository.deleteByLabelId(duplicateId)).thenReturn(5);

            // When
            MergeResult result = mergeService.merge(duplicateId, canonicalId);

            // Then
            assertThat(result.canonicalId()).isEqualTo(canonicalId);
            assertThat(result.canonicalDisplayName()).isEqualTo("Optimistic");
            assertThat(result.duplicateId()).isEqualTo(duplicateId);
            assertThat(result.duplicateDisplayName()).isEqualTo("Hopeful");
            assertThat(result.quotesReassigned()).isEqualTo(5);
            assertThat(result.mergedAt()).isEqualTo(Instant.parse("2026-01-27T12:00:00Z"));

            verify(labelRepository).deleteById(duplicateId);
        }

        @Test
        @DisplayName("should throw when duplicate label not found")
        void shouldThrowWhenDuplicateNotFound() {
            // Given
            when(labelRepository.findById(duplicateId)).thenReturn(Optional.empty());

            // When/Then
            assertThatThrownBy(() -> mergeService.merge(duplicateId, canonicalId))
                    .isInstanceOf(LabelNotFoundException.class)
                    .hasMessageContaining(duplicateId.toString());

            verifyNoInteractions(quoteLabelRepository);
        }

        @Test
        @DisplayName("should throw when canonical label not found")
        void shouldThrowWhenCanonicalNotFound() {
            // Given
            when(labelRepository.findById(duplicateId)).thenReturn(Optional.of(duplicateLabel));
            when(labelRepository.findById(canonicalId)).thenReturn(Optional.empty());

            // When/Then
            assertThatThrownBy(() -> mergeService.merge(duplicateId, canonicalId))
                    .isInstanceOf(LabelNotFoundException.class)
                    .hasMessageContaining(canonicalId.toString());

            verifyNoInteractions(quoteLabelRepository);
        }

        @Test
        @DisplayName("should throw when merging label into itself")
        void shouldThrowWhenMergingIntoSelf() {
            // When/Then
            assertThatThrownBy(() -> mergeService.merge(duplicateId, duplicateId))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Cannot merge label into itself");

            verifyNoInteractions(labelRepository);
            verifyNoInteractions(quoteLabelRepository);
        }

        @Test
        @DisplayName("should handle merge with zero quotes")
        void shouldHandleMergeWithZeroQuotes() {
            // Given - no quotes to reassign
            when(labelRepository.findById(duplicateId)).thenReturn(Optional.of(duplicateLabel));
            when(labelRepository.findById(canonicalId)).thenReturn(Optional.of(canonicalLabel));
            when(quoteLabelRepository.reassignQuotes(duplicateId, canonicalId)).thenReturn(0);
            when(quoteLabelRepository.deleteByLabelId(duplicateId)).thenReturn(0);

            // When
            MergeResult result = mergeService.merge(duplicateId, canonicalId);

            // Then
            assertThat(result.quotesReassigned()).isEqualTo(0);
            verify(labelRepository).deleteById(duplicateId);
        }
    }
}
