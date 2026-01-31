package io.github.myersadamk.quotive.domain.embed;

import static io.github.myersadamk.quotive.data.entity.QuoteTestBuilder.aQuote;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import io.github.myersadamk.quotive.config.EmbeddingConfig;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;

@ExtendWith(MockitoExtension.class)
@DisplayName("QuoteEmbedder Tests")
class QuoteEmbedderTest {

    @Mock
    EmbeddingModel embeddingModel;

    Clock clock = Clock.systemDefaultZone();
    EmbeddingConfig config;
    QuoteEmbedder embedder;

    @BeforeEach
    void setUp() {
        config = new EmbeddingConfig("mxbai-embed-large", "v1", 1024, 10, 60, 60000L);
        embedder = new QuoteEmbedder(embeddingModel, config, clock);
    }

    Entity<UUID, Quote> toEntity(Quote quote) {
        return new Entity<>(UUID.randomUUID(), quote, new EntityMetadata(Instant.now(), Instant.now(), true));
    }

    @Nested
    @DisplayName("embed")
    class Embed {

        @Test
        @DisplayName("Should return empty list for empty input")
        void shouldReturnEmptyForEmptyInput() {
            // When
            var result = embedder.embed(List.of());

            // Then
            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("Should generate embeddings for quotes")
        void shouldGenerateEmbeddingsForQuotes() {
            // Given
            var quote1 = toEntity(aQuote().text("First quote").build());
            var quote2 = toEntity(aQuote().text("Second quote").build());

            var embedding1 = new Embedding(new float[1024], 0);
            var embedding2 = new Embedding(new float[1024], 1);
            var response = new EmbeddingResponse(List.of(embedding1, embedding2));

            when(embeddingModel.call(any(EmbeddingRequest.class))).thenReturn(response);

            // When
            var results = embedder.embed(List.of(quote1, quote2));

            // Then
            assertThat(results).hasSize(2);
            assertThat(results.get(0).entityId()).isEqualTo(quote1.id());
            assertThat(results.get(0).sourceName()).isEqualTo("mxbai-embed-large");
            assertThat(results.get(0).sourceVersion()).isEqualTo("v1");
            assertThat(results.get(0).dimension()).isEqualTo(1024);
            assertThat(results.get(1).entityId()).isEqualTo(quote2.id());
        }

        @Test
        @DisplayName("Should throw EmbeddingException on failure")
        void shouldThrowEmbeddingExceptionOnFailure() {
            // Given
            var quote = toEntity(aQuote().text("Test quote").build());

            when(embeddingModel.call(any(EmbeddingRequest.class)))
                    .thenThrow(new RuntimeException("Ollama unavailable"));

            // When/Then
            assertThatThrownBy(() -> embedder.embed(List.of(quote)))
                    .isInstanceOf(EmbeddingException.class)
                    .hasMessageContaining("Failed to generate embeddings");
        }
    }
}
