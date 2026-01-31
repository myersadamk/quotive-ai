package io.github.myersadamk.quotive.api.adapter.graphql.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import graphql.schema.DataFetchingEnvironment;
import io.github.myersadamk.quotive.api.adapter.graphql.dataloader.LabelBatchLoader;
import io.github.myersadamk.quotive.api.adapter.graphql.model.LabelModel;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.domain.label.LabelQueryService;
import io.github.myersadamk.quotive.domain.label.model.Label;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.dataloader.DataLoader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for LabelQueryController.
 * Uses typed mocks and captors; localizes unchecked cast to the stubbing site.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("LabelQueryController Unit Tests")
class LabelQueryControllerTest {

    @Mock
    private LabelQueryService labelQueryService;

    @Mock
    private DataFetchingEnvironment env;

    @Mock
    private DataLoader<UUID, LabelModel> labelLoaderMock;

    @InjectMocks
    private LabelQueryController controller;

    @Captor
    private ArgumentCaptor<List<UUID>> idListCaptor;

    private Entity<UUID, Label> testLabel;
    private LabelModel testLabelModel;
    private UUID testLabelId;

    @BeforeEach
    void setUp() {
        Label label = Label.builder()
                .key("mood.calm")
                .displayName("Calm")
                .category("mood")
                .build();

        testLabelId = UUID.randomUUID();
        testLabel = new Entity<>(
                testLabelId,
                label,
                EntityMetadata.builder()
                        .createdAt(Instant.now())
                        .updatedAt(Instant.now())
                        .build());

        testLabelModel =
                new LabelModel(testLabelId.toString(), "mood.calm", "Calm", "mood", 0.92f, "Reflects inner peace");
    }

    @Test
    @DisplayName("labels() should return all labels via DataLoader")
    void labelsShouldReturnAllLabels() throws Exception {
        // Given
        when(labelQueryService.findAll()).thenReturn(List.of(testLabel));
        when(env.<UUID, LabelModel>getDataLoader(LabelBatchLoader.REGISTRY_KEY)).thenReturn(labelLoaderMock);
        var expectedIds = List.of(testLabelId);
        when(labelLoaderMock.loadMany(expectedIds))
                .thenReturn(CompletableFuture.completedFuture(List.of(testLabelModel)));

        // When
        CompletableFuture<List<LabelModel>> resultFuture = controller.labels(env);
        List<LabelModel> result = resultFuture.get();

        // Then
        assertThat(result).hasSize(1);
        assertThat(result.get(0).key()).isEqualTo("mood.calm");
        assertThat(result.get(0).displayName()).isEqualTo("Calm");
        assertThat(result.get(0).category()).isEqualTo("mood");

        verify(labelLoaderMock).loadMany(idListCaptor.capture());
        assertThat(idListCaptor.getValue()).containsExactly(testLabelId);
    }

    @Test
    @DisplayName("labelsByCategory() should filter by category via DataLoader")
    void labelsByCategoryShouldFilterByCategory() throws Exception {
        // Given
        when(labelQueryService.findByCategory("mood")).thenReturn(List.of(testLabel));
        when(env.<UUID, LabelModel>getDataLoader(LabelBatchLoader.REGISTRY_KEY)).thenReturn(labelLoaderMock);
        var expectedIds = List.of(testLabelId);
        when(labelLoaderMock.loadMany(expectedIds))
                .thenReturn(CompletableFuture.completedFuture(List.of(testLabelModel)));

        // When
        CompletableFuture<List<LabelModel>> resultFuture = controller.labelsByCategory("mood", env);
        List<LabelModel> result = resultFuture.get();

        // Then
        assertThat(result).hasSize(1);
        assertThat(result.get(0).category()).isEqualTo("mood");

        verify(labelLoaderMock).loadMany(idListCaptor.capture());
        assertThat(idListCaptor.getValue()).containsExactly(testLabelId);
    }

    @Test
    @DisplayName("labelsByCategory() should return empty for nonexistent category")
    void labelsByCategoryShouldReturnEmptyForNonexistentCategory() throws Exception {
        // Given
        when(labelQueryService.findByCategory("nonexistent")).thenReturn(List.of());
        when(env.<UUID, LabelModel>getDataLoader(LabelBatchLoader.REGISTRY_KEY)).thenReturn(labelLoaderMock);
        List<UUID> expectedIds = List.of();
        when(labelLoaderMock.loadMany(expectedIds)).thenReturn(CompletableFuture.completedFuture(List.of()));

        // When
        CompletableFuture<List<LabelModel>> resultFuture = controller.labelsByCategory("nonexistent", env);
        List<LabelModel> result = resultFuture.get();

        // Then
        assertThat(result).isEmpty();
        verify(labelQueryService).findByCategory("nonexistent");

        verify(labelLoaderMock).loadMany(idListCaptor.capture());
        assertThat(idListCaptor.getValue()).isEmpty();
    }
}
