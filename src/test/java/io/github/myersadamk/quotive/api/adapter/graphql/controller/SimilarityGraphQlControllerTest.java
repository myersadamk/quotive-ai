package io.github.myersadamk.quotive.api.adapter.graphql.controller;

import static io.github.myersadamk.quotive.data.entity.QuoteTestBuilder.aQuote;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import io.github.myersadamk.quotive.api.adapter.graphql.model.QuoteModel;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.domain.embed.EmbeddingNotFoundException;
import io.github.myersadamk.quotive.domain.quote.QuoteSimilarityService;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
@DisplayName("SimilarityGraphQlController Tests")
class SimilarityGraphQlControllerTest {

    @Mock
    QuoteSimilarityService quoteSimilarityService;

    @InjectMocks
    SimilarityGraphQlController controller;

    Entity<UUID, Quote> toEntity(UUID id, Quote quote) {
        return new Entity<>(
                id,
                quote,
                new EntityMetadata(
                        OffsetDateTime.now().toInstant(), OffsetDateTime.now().toInstant(), true));
    }

    @Nested
    @DisplayName("similarQuotes")
    class SimilarQuotes {

        @Test
        @DisplayName("Should return similar quotes as QuoteModels")
        void shouldReturnSimilarQuotes() {
            // Given
            UUID sourceId = UUID.randomUUID();
            UUID similarId = UUID.randomUUID();

            var similarQuote =
                    toEntity(similarId, aQuote().text("Similar quote").build());

            when(quoteSimilarityService.findSimilar(sourceId, 5)).thenReturn(List.of(similarQuote));

            // When
            List<QuoteModel> results = controller.similarQuotes(sourceId, 5);

            // Then
            assertThat(results).hasSize(1);
            assertThat(results.get(0).id()).isEqualTo(similarId.toString());
            assertThat(results.get(0).text()).isEqualTo("Similar quote");
        }

        @Test
        @DisplayName("Should propagate EmbeddingNotFoundException")
        void shouldPropagateException() {
            // Given
            UUID sourceId = UUID.randomUUID();

            when(quoteSimilarityService.findSimilar(sourceId, 5)).thenThrow(new EmbeddingNotFoundException(sourceId));

            // When/Then
            assertThatThrownBy(() -> controller.similarQuotes(sourceId, 5))
                    .isInstanceOf(EmbeddingNotFoundException.class);
        }
    }
}
