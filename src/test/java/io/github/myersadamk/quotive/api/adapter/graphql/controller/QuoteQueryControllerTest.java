package io.github.myersadamk.quotive.api.adapter.graphql.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import graphql.schema.DataFetchingEnvironment;
import io.github.myersadamk.quotive.api.adapter.graphql.dataloader.QuoteBatchLoader;
import io.github.myersadamk.quotive.api.adapter.graphql.model.QuoteModel;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.domain.quote.QuoteQueryService;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.dataloader.DataLoader;
import org.jetbrains.annotations.NotNull;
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
 * Unit tests for QuoteQueryController.
 * Uses typed mocks and typed captors, with a localized unchecked cast only at the erased API boundary.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("QuoteQueryController Unit Tests")
class QuoteQueryControllerTest {

    @Mock
    private QuoteQueryService quoteQueryService;

    @Mock
    private DataFetchingEnvironment env;

    @Mock
    private DataLoader<@NotNull UUID, @NotNull QuoteModel> quoteLoaderMock;

    @InjectMocks
    private QuoteQueryController controller;

    @Captor
    private ArgumentCaptor<List<UUID>> uuidListCaptor;

    private Entity<UUID, Quote> testQuote;
    private UUID testQuoteId;
    private QuoteModel testQuoteModel;

    @BeforeEach
    void setUp() {
        testQuoteId = UUID.randomUUID();
        Quote quote = Quote.builder()
                .text("The only way to do great work is to love what you do.")
                .authorName("Steve Jobs")
                .sourceTitle("Stanford Commencement Speech")
                .sourceYear(2005)
                .build();

        testQuote = new Entity<>(
                testQuoteId,
                quote,
                EntityMetadata.builder()
                        .createdAt(Instant.now())
                        .updatedAt(Instant.now())
                        .build());

        testQuoteModel = new QuoteModel(
                testQuoteId.toString(),
                "The only way to do great work is to love what you do.",
                "Steve Jobs",
                "Stanford Commencement Speech",
                2005);
    }

    @Test
    @DisplayName("quote() should delegate to DataLoader")
    void quoteShouldDelegateToDataLoader() throws Exception {
        // Given
        when(env.<UUID, QuoteModel>getDataLoader(QuoteBatchLoader.REGISTRY_KEY)).thenReturn(quoteLoaderMock);
        when(quoteLoaderMock.load(testQuoteId)).thenReturn(CompletableFuture.completedFuture(testQuoteModel));

        // When
        CompletableFuture<QuoteModel> resultFuture = controller.quote(testQuoteId.toString(), env);
        QuoteModel result = resultFuture.get();

        // Then
        assertThat(result).isNotNull();
        assertThat(result.id()).isEqualTo(testQuoteId.toString());
        assertThat(result.text()).isEqualTo("The only way to do great work is to love what you do.");
        assertThat(result.authorName()).isEqualTo("Steve Jobs");
        assertThat(result.source()).isEqualTo("Stanford Commencement Speech");
        assertThat(result.sourceYear()).isEqualTo(2005);

        verify(quoteLoaderMock).load(testQuoteId);
    }

    @Test
    @DisplayName("fetchQuotes() should return list of quotes via DataLoader")
    void fetchQuotesShouldReturnListOfQuotes() throws Exception {
        // Given
        when(quoteQueryService.fetchQuotes(List.of(), null, 20, 0)).thenReturn(List.of(testQuote));
        when(quoteQueryService.fetchQuotes(List.of(), null, 20, 0)).thenReturn(List.of(testQuote));
        when(env.<UUID, QuoteModel>getDataLoader(QuoteBatchLoader.REGISTRY_KEY)).thenReturn(quoteLoaderMock);
        var expectedIds = List.of(testQuoteId);
        when(quoteLoaderMock.loadMany(expectedIds))
                .thenReturn(CompletableFuture.completedFuture(List.of(testQuoteModel)));

        // When
        CompletableFuture<List<QuoteModel>> resultsFuture = controller.fetchQuotes(null, null, null, null, env);
        List<QuoteModel> results = resultsFuture.get();

        // Then
        assertThat(results).hasSize(1);
        assertThat(results.get(0).text()).isEqualTo("The only way to do great work is to love what you do.");

        verify(quoteLoaderMock).loadMany(uuidListCaptor.capture());
        assertThat(uuidListCaptor.getValue()).containsExactly(testQuoteId);
    }

    @Test
    @DisplayName("fetchQuotes() should accept tags filter")
    void fetchQuotesShouldAcceptTagsFilter() throws Exception {
        // Given
        List<String> tags = List.of("mood.calm", "topic.courage");
        when(quoteQueryService.fetchQuotes(tags, null, 20, 0)).thenReturn(List.of(testQuote));
        when(env.<UUID, QuoteModel>getDataLoader(QuoteBatchLoader.REGISTRY_KEY)).thenReturn(quoteLoaderMock);
        var expectedIds = List.of(testQuoteId);
        when(quoteLoaderMock.loadMany(expectedIds))
                .thenReturn(CompletableFuture.completedFuture(List.of(testQuoteModel)));

        // When
        CompletableFuture<List<QuoteModel>> resultsFuture = controller.fetchQuotes(tags, null, null, null, env);
        List<QuoteModel> results = resultsFuture.get();

        // Then
        assertThat(results).hasSize(1);
        verify(quoteLoaderMock).loadMany(uuidListCaptor.capture());
        assertThat(uuidListCaptor.getValue()).containsExactly(testQuoteId);
    }

    @Test
    @DisplayName("fetchQuotes() should accept custom limit and offset")
    void fetchQuotesShouldAcceptCustomLimitAndOffset() throws Exception {
        // Given
        when(quoteQueryService.fetchQuotes(List.of(), null, 10, 5)).thenReturn(List.of(testQuote));
        when(env.<UUID, QuoteModel>getDataLoader(QuoteBatchLoader.REGISTRY_KEY)).thenReturn(quoteLoaderMock);
        var expectedIds = List.of(testQuoteId);
        when(quoteLoaderMock.loadMany(expectedIds))
                .thenReturn(CompletableFuture.completedFuture(List.of(testQuoteModel)));

        // When
        CompletableFuture<List<QuoteModel>> resultsFuture = controller.fetchQuotes(null, null, 10, 5, env);
        List<QuoteModel> results = resultsFuture.get();

        // Then
        assertThat(results).hasSize(1);
        verify(quoteLoaderMock).loadMany(uuidListCaptor.capture());
        assertThat(uuidListCaptor.getValue()).containsExactly(testQuoteId);
    }

    @Test
    @DisplayName("fetchQuotes() should accept userId")
    void fetchQuotesShouldAcceptUserId() throws Exception {
        // Given
        UUID userId = UUID.randomUUID();
        when(quoteQueryService.fetchQuotes(List.of(), userId, 20, 0)).thenReturn(List.of(testQuote));
        when(env.<UUID, QuoteModel>getDataLoader(QuoteBatchLoader.REGISTRY_KEY)).thenReturn(quoteLoaderMock);
        var expectedIds = List.of(testQuoteId);
        when(quoteLoaderMock.loadMany(expectedIds))
                .thenReturn(CompletableFuture.completedFuture(List.of(testQuoteModel)));

        // When
        CompletableFuture<List<QuoteModel>> resultsFuture =
                controller.fetchQuotes(null, userId.toString(), null, null, env);
        List<QuoteModel> results = resultsFuture.get();

        // Then
        assertThat(results).hasSize(1);
        verify(quoteLoaderMock).loadMany(uuidListCaptor.capture());
        assertThat(uuidListCaptor.getValue()).containsExactly(testQuoteId);
    }
}
