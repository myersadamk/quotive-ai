package io.github.myersadamk.quotive.domain.quote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.data.repository.QuoteRepository;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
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
 * Unit tests for QuoteQueryService.
 * Tests verify service layer logic in isolation using mocked repositories.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("QuoteQueryService Unit Tests")
class QuoteQueryServiceTest {

    @Mock
    private QuoteRepository quoteRepository;

    @InjectMocks
    private QuoteQueryService service;

    private Entity<UUID, Quote> testQuoteEntity;
    private UUID testQuoteId;

    @BeforeEach
    void setUp() {
        testQuoteId = UUID.randomUUID();
        Quote testQuote = Quote.builder()
                .text("To be or not to be")
                .authorName("William Shakespeare")
                .build();
        var metadata = EntityMetadata.builder().build();
        testQuoteEntity = new Entity<>(testQuoteId, testQuote, metadata);
    }

    @Nested
    @DisplayName("findByIds")
    class FindByIds {

        @Test
        @DisplayName("should return quotes for valid IDs")
        void shouldReturnQuotesForValidIds() {
            // Given
            UUID id1 = UUID.randomUUID();
            UUID id2 = UUID.randomUUID();
            List<UUID> ids = List.of(id1, id2);
            List<Entity<UUID, Quote>> quotes = List.of(testQuoteEntity);
            when(quoteRepository.findByIds(ids)).thenReturn(quotes);

            // When
            List<Entity<UUID, Quote>> result = service.findByIds(ids);

            // Then
            assertThat(result).hasSize(1);
            verify(quoteRepository).findByIds(ids);
        }

        @Test
        @DisplayName("should return empty list for non-existent IDs")
        void shouldReturnEmptyListForNonExistentIds() {
            // Given
            List<UUID> ids = List.of(UUID.randomUUID());
            when(quoteRepository.findByIds(ids)).thenReturn(List.of());

            // When
            List<Entity<UUID, Quote>> result = service.findByIds(ids);

            // Then
            assertThat(result).isEmpty();
            verify(quoteRepository).findByIds(ids);
        }

        @Test
        @DisplayName("should handle empty ID list")
        void shouldHandleEmptyIdList() {
            // Given
            List<UUID> emptyIds = List.of();
            when(quoteRepository.findByIds(emptyIds)).thenReturn(List.of());

            // When
            List<Entity<UUID, Quote>> result = service.findByIds(emptyIds);

            // Then
            assertThat(result).isEmpty();
            verify(quoteRepository).findByIds(emptyIds);
        }
    }
}
