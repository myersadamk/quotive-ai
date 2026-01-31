package io.github.myersadamk.quotive.api.adapter.graphql.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import graphql.schema.DataFetchingEnvironment;
import io.github.myersadamk.quotive.api.adapter.graphql.dataloader.QuoteLabelsWithEdgeDataBatchLoader;
import io.github.myersadamk.quotive.api.adapter.graphql.model.LabelModel;
import io.github.myersadamk.quotive.api.adapter.graphql.model.QuoteModel;
import io.github.myersadamk.quotive.domain.quote.QuoteQueryService;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.dataloader.DataLoader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for QuoteQueryController.labels() field resolver.
 * Uses typed mocks with explicit generic type parameters - no casts, no raw types.
 *
 * <p>Tests updated for single-step DataLoader that returns List&lt;LabelModel&gt; with edge data.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("QuoteQueryController.labels() Unit Tests")
class QuoteQueryControllerLabelsTest {

    @Mock
    private QuoteQueryService quoteQueryService;

    @Mock
    private DataFetchingEnvironment env;

    @Mock
    private DataLoader<UUID, QuoteLabelsWithEdgeDataBatchLoader.LoadedLabels> labelsLoaderMock;

    @InjectMocks
    private QuoteQueryController controller;

    @Captor
    private ArgumentCaptor<UUID> quoteIdCaptor;

    private QuoteModel testQuote;
    private UUID quoteId;
    private QuoteLabelsWithEdgeDataBatchLoader.LoadedLabels testLabelsWrapper;

    @BeforeEach
    void setUp() {
        quoteId = UUID.randomUUID();
        testQuote = new QuoteModel(
                quoteId.toString(),
                "The only way to do great work is to love what you do.",
                "Steve Jobs",
                "Stanford Commencement Speech",
                2005);

        UUID labelId1 = UUID.randomUUID();
        UUID labelId2 = UUID.randomUUID();

        List<LabelModel> testLabels = List.of(
                new LabelModel(labelId1.toString(), "mood.calm", "Calm", "mood", 0.92f, "Reflects inner peace"),
                new LabelModel(
                        labelId2.toString(),
                        "topic.resilience",
                        "Resilience",
                        "topic",
                        0.88f,
                        "Emphasizes perseverance"));

        testLabelsWrapper = new QuoteLabelsWithEdgeDataBatchLoader.LoadedLabels(testLabels);
    }

    @Nested
    @DisplayName("labels() field resolution")
    class LabelsFieldResolution {

        @Test
        @DisplayName("should resolve labels via single-step DataLoader with edge data")
        void shouldResolveLabelsViaSingleStepDataLoaderWithEdgeData() throws Exception {
            // Given - use explicit generic type parameters
            when(env.<UUID, QuoteLabelsWithEdgeDataBatchLoader.LoadedLabels>getDataLoader(
                            QuoteLabelsWithEdgeDataBatchLoader.REGISTRY_KEY))
                    .thenReturn(labelsLoaderMock);
            when(labelsLoaderMock.load(quoteId)).thenReturn(CompletableFuture.completedFuture(testLabelsWrapper));

            // When
            CompletableFuture<List<LabelModel>> resultFuture = controller.labels(testQuote, env);
            List<LabelModel> result = resultFuture.get();

            // Then
            assertThat(result).hasSize(2);
            assertThat(result.get(0).key()).isEqualTo("mood.calm");
            assertThat(result.get(0).confidence()).isEqualTo(0.92f);
            assertThat(result.get(0).rationale()).isEqualTo("Reflects inner peace");
            assertThat(result.get(1).key()).isEqualTo("topic.resilience");
            assertThat(result.get(1).confidence()).isEqualTo(0.88f);
            assertThat(result.get(1).rationale()).isEqualTo("Emphasizes perseverance");

            // Verify DataLoader interaction
            verify(labelsLoaderMock).load(quoteIdCaptor.capture());
            assertThat(quoteIdCaptor.getValue()).isEqualTo(quoteId);
        }

        @Test
        @DisplayName("should return empty list when quote has no labels")
        void shouldReturnEmptyListWhenQuoteHasNoLabels() throws Exception {
            // Given
            when(env.<UUID, QuoteLabelsWithEdgeDataBatchLoader.LoadedLabels>getDataLoader(
                            QuoteLabelsWithEdgeDataBatchLoader.REGISTRY_KEY))
                    .thenReturn(labelsLoaderMock);
            when(labelsLoaderMock.load(quoteId))
                    .thenReturn(CompletableFuture.completedFuture(
                            new QuoteLabelsWithEdgeDataBatchLoader.LoadedLabels(List.of())));

            // When
            CompletableFuture<List<LabelModel>> resultFuture = controller.labels(testQuote, env);
            List<LabelModel> result = resultFuture.get();

            // Then
            assertThat(result).isEmpty();

            // Verify loader was called
            verify(labelsLoaderMock).load(quoteId);
        }

        @Test
        @DisplayName("should return empty list when loader returns null")
        void shouldReturnEmptyListWhenLoaderReturnsNull() throws Exception {
            // Given
            when(env.<UUID, QuoteLabelsWithEdgeDataBatchLoader.LoadedLabels>getDataLoader(
                            QuoteLabelsWithEdgeDataBatchLoader.REGISTRY_KEY))
                    .thenReturn(labelsLoaderMock);
            when(labelsLoaderMock.load(quoteId)).thenReturn(CompletableFuture.completedFuture(null));

            // When
            CompletableFuture<List<LabelModel>> resultFuture = controller.labels(testQuote, env);
            List<LabelModel> result = resultFuture.get();

            // Then
            assertThat(result).isEmpty();
            verify(labelsLoaderMock).load(quoteId);
        }
    }

    @Nested
    @DisplayName("Error handling")
    class ErrorHandling {

        @Test
        @DisplayName("should handle malformed quote ID gracefully")
        void shouldHandleMalformedQuoteIdGracefully() throws Exception {
            // Given - quote with malformed UUID
            QuoteModel badQuote = new QuoteModel("not-a-uuid", "Test text", "Author", null, null);

            // When
            CompletableFuture<List<LabelModel>> resultFuture = controller.labels(badQuote, env);
            List<LabelModel> result = resultFuture.get();

            // Then - returns empty list without throwing
            assertThat(result).isEmpty();
            // Verify no loader interactions occurred
        }

        @Test
        @DisplayName("should handle missing loader gracefully")
        void shouldHandleMissingLoaderGracefully() throws Exception {
            // Given - env returns null for loader
            when(env.<UUID, QuoteLabelsWithEdgeDataBatchLoader.LoadedLabels>getDataLoader(
                            QuoteLabelsWithEdgeDataBatchLoader.REGISTRY_KEY))
                    .thenReturn(null);

            // When
            CompletableFuture<List<LabelModel>> resultFuture = controller.labels(testQuote, env);
            List<LabelModel> result = resultFuture.get();

            // Then - returns empty list without throwing
            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("should handle loader failure gracefully")
        void shouldHandleLoaderFailureGracefully() throws Exception {
            // Given - loader throws exception
            when(env.<UUID, QuoteLabelsWithEdgeDataBatchLoader.LoadedLabels>getDataLoader(
                            QuoteLabelsWithEdgeDataBatchLoader.REGISTRY_KEY))
                    .thenReturn(labelsLoaderMock);

            CompletableFuture<QuoteLabelsWithEdgeDataBatchLoader.LoadedLabels> failedFuture = new CompletableFuture<>();
            failedFuture.completeExceptionally(new RuntimeException("Database connection lost"));
            when(labelsLoaderMock.load(quoteId)).thenReturn(failedFuture);

            // When
            CompletableFuture<List<LabelModel>> resultFuture = controller.labels(testQuote, env);
            List<LabelModel> result = resultFuture.get();

            // Then - returns empty list instead of propagating exception
            assertThat(result).isEmpty();
        }
    }
}
