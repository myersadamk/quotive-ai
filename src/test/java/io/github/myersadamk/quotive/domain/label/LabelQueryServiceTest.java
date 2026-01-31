package io.github.myersadamk.quotive.domain.label;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.data.repository.LabelRepository;
import io.github.myersadamk.quotive.domain.label.model.Label;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for LabelQueryService.
 * Tests verify the service layer logic in isolation using mocked repositories.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("LabelQueryService Unit Tests")
class LabelQueryServiceTest {

    @Mock
    private LabelRepository labelRepository;

    @InjectMocks
    private LabelQueryService service;

    private Entity<UUID, Label> testLabelEntity;

    @BeforeEach
    void setUp() {
        UUID labelId = UUID.randomUUID();
        Label testLabel = Label.builder()
                .key("mood.calm")
                .displayName("Calm")
                .category("mood")
                .build();
        var metadata = EntityMetadata.builder().build();
        testLabelEntity = new Entity<>(labelId, testLabel, metadata);
    }

    @Nested
    @DisplayName("findAll")
    class FindAll {

        @Test
        @DisplayName("should return all labels from repository")
        void shouldReturnAllLabels() {
            // Given
            List<Entity<UUID, Label>> labels = List.of(testLabelEntity);
            when(labelRepository.findAll()).thenReturn(labels);

            // When
            List<Entity<UUID, Label>> result = service.findAll();

            // Then
            assertThat(result).hasSize(1);
            assertThat(result.get(0).data().key()).isEqualTo("mood.calm");
            assertThat(result.get(0).data().displayName()).isEqualTo("Calm");
            verify(labelRepository).findAll();
        }

        @Test
        @DisplayName("should return empty list when no labels exist")
        void shouldReturnEmptyListWhenNoLabels() {
            // Given
            when(labelRepository.findAll()).thenReturn(List.of());

            // When
            List<Entity<UUID, Label>> result = service.findAll();

            // Then
            assertThat(result).isEmpty();
            verify(labelRepository).findAll();
        }
    }

    @Nested
    @DisplayName("findByCategory")
    class FindByCategory {

        @Test
        @DisplayName("should return labels filtered by category")
        void shouldReturnLabelsByCategory() {
            // Given
            List<Entity<UUID, Label>> moodLabels = List.of(testLabelEntity);
            when(labelRepository.findByCategory("mood")).thenReturn(moodLabels);

            // When
            List<Entity<UUID, Label>> result = service.findByCategory("mood");

            // Then
            assertThat(result).hasSize(1);
            assertThat(result.get(0).data().category()).isEqualTo("mood");
            verify(labelRepository).findByCategory("mood");
        }

        @Test
        @DisplayName("should return empty list when category has no labels")
        void shouldReturnEmptyListWhenCategoryEmpty() {
            // Given
            when(labelRepository.findByCategory("nonexistent")).thenReturn(List.of());

            // When
            List<Entity<UUID, Label>> result = service.findByCategory("nonexistent");

            // Then
            assertThat(result).isEmpty();
            verify(labelRepository).findByCategory("nonexistent");
        }
    }
}
