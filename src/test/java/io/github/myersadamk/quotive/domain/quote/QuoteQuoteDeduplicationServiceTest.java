package io.github.myersadamk.quotive.domain.quote;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.myersadamk.quotive.domain.quote.model.Quote;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("DeduplicationService")
class QuoteQuoteDeduplicationServiceTest {

    QuoteDeduplicationService service = new QuoteDeduplicationService();

    @Nested
    @DisplayName("computeKey")
    class ComputeKey {

        @Test
        @DisplayName("should compute consistent key for same quote")
        void shouldComputeConsistentKey() {
            // Given
            var quote = Quote.builder().text("Hello World").authorName("Author").build();

            // When
            var key1 = service.computeKey(quote);
            var key2 = service.computeKey(quote);

            // Then
            assertThat(key1).isEqualTo(key2);
            assertThat(key1).hasSize(64); // SHA-256 hex
        }

        @Test
        @DisplayName("should normalize text before hashing (trim and lowercase)")
        void shouldNormalizeTextBeforeHashing() {
            // Given: Same text with different whitespace/case
            var quote1 =
                    Quote.builder().text("  Hello World  ").authorName("Author").build();
            var quote2 =
                    Quote.builder().text("hello world").authorName("Author").build();

            // When
            var key1 = service.computeKey(quote1);
            var key2 = service.computeKey(quote2);

            // Then: Should produce same key
            assertThat(key1).isEqualTo(key2);
        }

        @Test
        @DisplayName("should produce different keys for different text")
        void shouldProduceDifferentKeysForDifferentText() {
            // Given
            var quote1 =
                    Quote.builder().text("Hello World").authorName("Author").build();
            var quote2 =
                    Quote.builder().text("Goodbye World").authorName("Author").build();

            // When
            var key1 = service.computeKey(quote1);
            var key2 = service.computeKey(quote2);

            // Then
            assertThat(key1).isNotEqualTo(key2);
        }

        @Test
        @DisplayName("should handle null text gracefully")
        void shouldHandleNullText() {
            // Given
            var quote = Quote.builder().text(null).authorName("Author").build();

            // When
            var key = service.computeKey(quote);

            // Then
            assertThat(key).hasSize(64); // Still returns valid SHA-256
        }
    }

    @Nested
    @DisplayName("filterNew")
    class FilterNew {

        @Test
        @DisplayName("should filter out existing quotes")
        void shouldFilterOutExistingQuotes() {
            // Given
            var existing = Quote.builder().text("Existing").authorName("Author").build();
            var newQuote = Quote.builder().text("New").authorName("Author").build();
            var quotes = List.of(existing, newQuote);

            var existingKeys = Set.of(service.computeKey(existing));

            // When
            var filtered = service.filterNew(quotes, existingKeys);

            // Then
            assertThat(filtered).hasSize(1);
            assertThat(filtered.get(0).text()).isEqualTo("New");
        }

        @Test
        @DisplayName("should return all quotes when no existing keys")
        void shouldReturnAllWhenNoExistingKeys() {
            // Given
            var quote1 = Quote.builder().text("Quote 1").authorName("Author").build();
            var quote2 = Quote.builder().text("Quote 2").authorName("Author").build();
            var quotes = List.of(quote1, quote2);

            // When
            var filtered = service.filterNew(quotes, Set.of());

            // Then
            assertThat(filtered).hasSize(2);
        }

        @Test
        @DisplayName("should return empty list when all quotes exist")
        void shouldReturnEmptyWhenAllExist() {
            // Given
            var quote1 = Quote.builder().text("Quote 1").authorName("Author").build();
            var quote2 = Quote.builder().text("Quote 2").authorName("Author").build();
            var quotes = List.of(quote1, quote2);

            var existingKeys = Set.of(service.computeKey(quote1), service.computeKey(quote2));

            // When
            var filtered = service.filterNew(quotes, existingKeys);

            // Then
            assertThat(filtered).isEmpty();
        }
    }
}
