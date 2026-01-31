package io.github.myersadamk.quotive.domain.quote;

import static io.github.myersadamk.quotive.data.entity.QuoteTestBuilder.aQuote;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import io.github.myersadamk.quotive.config.EmbeddingConfig;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.data.repository.LabelRepository;
import io.github.myersadamk.quotive.data.repository.QuoteEmbeddingRepository;
import io.github.myersadamk.quotive.data.repository.QuoteRepository;
import io.github.myersadamk.quotive.domain.embed.EmbeddingNotFoundException;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import io.github.myersadamk.quotive.domain.quote.model.QuoteEmbedding;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.embedding.EmbeddingModel;

@ExtendWith(MockitoExtension.class)
@DisplayName("SimilarityService Tests")
class QuoteSimilarityServiceTest {

    @Mock
    QuoteEmbeddingRepository embeddingRepository;

    @Mock
    QuoteRepository quoteRepository;

    @Mock
    LabelRepository labelRepository;

    @Mock
    EmbeddingModel embeddingModel;

    @Captor
    ArgumentCaptor<QuoteSimilarityService.FindEmbeddingsQuery> queryCaptor;

    EmbeddingConfig config;
    QuoteSimilarityService service;

    @BeforeEach
    void setUp() {
        config = new EmbeddingConfig("mxbai-embed-large", "v1", 1024, 10, 60, 60000L);
        service = new QuoteSimilarityService(
                embeddingRepository, quoteRepository, labelRepository, embeddingModel, config);
    }

    Entity<UUID, Quote> toEntity(UUID id, Quote quote) {
        return new Entity<>(
                id,
                quote,
                new EntityMetadata(
                        OffsetDateTime.now().toInstant(), OffsetDateTime.now().toInstant(), true));
    }

    @Nested
    @DisplayName("findSimilar")
    class FindSimilar {

        @Test
        @DisplayName("Should throw EmbeddingNotFoundException when quote has no embedding")
        void shouldThrowWhenNoEmbedding() {
            // Given
            UUID quoteId = UUID.randomUUID();
            when(embeddingRepository.findByQuoteId(quoteId, "mxbai-embed-large", "v1"))
                    .thenReturn(Optional.empty());

            // When/Then
            assertThatThrownBy(() -> service.findSimilar(quoteId, 5)).isInstanceOf(EmbeddingNotFoundException.class);
        }

        @Test
        @DisplayName("Should return similar quotes excluding source")
        void shouldReturnSimilarQuotesExcludingSource() {
            // Given
            UUID sourceId = UUID.randomUUID();
            UUID similarId1 = UUID.randomUUID();
            UUID similarId2 = UUID.randomUUID();

            List<Float> embedding = List.of(0.1f, 0.2f, 0.3f);
            var quoteEmbedding = QuoteEmbedding.builder()
                    .quoteId(sourceId)
                    .modelName("mxbai-embed-large")
                    .modelVersion("v1")
                    .dim(1024)
                    .embedding(embedding)
                    .build();

            when(embeddingRepository.findByQuoteId(sourceId, "mxbai-embed-large", "v1"))
                    .thenReturn(Optional.of(quoteEmbedding));

            // Search returns source + 2 similar (source should be filtered out)
            when(embeddingRepository.search(queryCaptor.capture()))
                    .thenReturn(List.of(sourceId, similarId1, similarId2));

            var quote1 = toEntity(similarId1, aQuote().text("Similar 1").build());
            var quote2 = toEntity(similarId2, aQuote().text("Similar 2").build());
            when(quoteRepository.findByIds(List.of(similarId1, similarId2))).thenReturn(List.of(quote1, quote2));

            // When
            var results = service.findSimilar(sourceId, 2);

            // Then
            assertThat(results).hasSize(2);
            assertThat(results.get(0).id()).isEqualTo(similarId1);
            assertThat(results.get(1).id()).isEqualTo(similarId2);

            // Verify query used correct limit (+1 for self-match filtering)
            var capturedQuery = queryCaptor.getValue();
            assertThat(capturedQuery.limit()).isEqualTo(3);
            assertThat(capturedQuery.modelName()).isEqualTo("mxbai-embed-large");
        }
    }
}
