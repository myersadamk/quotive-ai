package io.github.myersadamk.quotive.data.repository;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.domain.quote.QuoteDeduplicationService;
import io.github.myersadamk.quotive.domain.quote.model.Attribution;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import io.github.myersadamk.quotive.test.DataJooqTest;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

@DataJooqTest
@Import({AttributionRepository.class, QuoteRepository.class, QuoteDeduplicationService.class})
@DisplayName("AttributionRepository")
class AttributionRepositoryTest {

    @Autowired
    AttributionRepository attributionRepository;

    @Autowired
    QuoteRepository quoteRepository;

    @BeforeEach
    void setUp() {
        attributionRepository.deleteAll();
        quoteRepository.deleteAll();
    }

    @Nested
    @DisplayName("save")
    class Save {

        @Test
        @DisplayName("should save an attribution and return entity with ID")
        void shouldSaveAttributionAndReturnEntityWithId() {
            // Given
            var quote = createQuote("Test quote text", "Albert Einstein, Relativity");
            var attribution = Attribution.builder()
                    .quoteId(quote.id())
                    .author("Albert Einstein")
                    .source("Relativity")
                    .rawValue("Albert Einstein, Relativity")
                    .build();

            // When
            var result = attributionRepository.save(attribution);

            // Then
            assertThat(result).isNotNull();
            assertThat(result.id()).isNotNull();
            assertThat(result.data().quoteId()).isEqualTo(quote.id());
            assertThat(result.data().author()).isEqualTo("Albert Einstein");
            assertThat(result.data().source()).isEqualTo("Relativity");
            assertThat(result.data().rawValue()).isEqualTo("Albert Einstein, Relativity");
        }

        @Test
        @DisplayName("should upsert when attribution already exists for quote")
        void shouldUpsertWhenAttributionAlreadyExistsForQuote() {
            // Given
            var quote = createQuote("Test quote", "Unknown, Some Source");
            var originalAttribution = Attribution.builder()
                    .quoteId(quote.id())
                    .author("Unknown")
                    .source("Some Source")
                    .rawValue("Unknown, Some Source")
                    .build();
            var savedOriginal = attributionRepository.save(originalAttribution);

            var updatedAttribution = Attribution.builder()
                    .quoteId(quote.id())
                    .author("Known Person")
                    .source("Updated Source")
                    .rawValue("Unknown, Some Source")
                    .build();

            // When
            var result = attributionRepository.save(updatedAttribution);

            // Then
            assertThat(result.id()).isEqualTo(savedOriginal.id());
            assertThat(result.data().author()).isEqualTo("Known Person");
            assertThat(result.data().source()).isEqualTo("Updated Source");
        }
    }

    @Nested
    @DisplayName("findByQuoteId")
    class FindByQuoteId {

        @Test
        @DisplayName("should return attribution when exists")
        void shouldReturnAttributionWhenExists() {
            // Given
            var quote = createQuote("Find me", "Author Name, Some Book");
            var attribution = Attribution.builder()
                    .quoteId(quote.id())
                    .author("Author Name")
                    .source("Some Book")
                    .rawValue("Author Name, Some Book")
                    .build();
            attributionRepository.save(attribution);

            // When
            var result = attributionRepository.findByQuoteId(quote.id());

            // Then
            assertThat(result).isPresent();
            assertThat(result.get().data().quoteId()).isEqualTo(quote.id());
            assertThat(result.get().data().author()).isEqualTo("Author Name");
            assertThat(result.get().data().source()).isEqualTo("Some Book");
        }

        @Test
        @DisplayName("should return empty when attribution does not exist")
        void shouldReturnEmptyWhenNotExists() {
            // Given
            var nonExistentQuoteId = UUID.randomUUID();

            // When
            var result = attributionRepository.findByQuoteId(nonExistentQuoteId);

            // Then
            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("findQuoteIdsWithoutAttribution")
    class FindQuoteIdsWithoutAttribution {

        @Test
        @DisplayName("should return quote IDs without attribution")
        void shouldReturnQuoteIdsWithoutAttribution() {
            // Given
            var quoteWithAttribution = createQuote("Has attribution", "Author A, Book A");
            var quoteWithoutAttribution = createQuote("No attribution", "Author B");

            var attribution = Attribution.builder()
                    .quoteId(quoteWithAttribution.id())
                    .author("Author A")
                    .source("Book A")
                    .rawValue("Author A, Book A")
                    .build();
            attributionRepository.save(attribution);

            // When
            var result = attributionRepository.findQuoteIdsWithoutAttribution(10);

            // Then
            assertThat(result).containsExactly(quoteWithoutAttribution.id());
            assertThat(result).doesNotContain(quoteWithAttribution.id());
        }

        @Test
        @DisplayName("should respect limit")
        void shouldRespectLimit() {
            // Given
            createQuote("Quote 1", "Author 1");
            createQuote("Quote 2", "Author 2");
            createQuote("Quote 3", "Author 3");

            // When
            var result = attributionRepository.findQuoteIdsWithoutAttribution(2);

            // Then
            assertThat(result).hasSize(2);
        }

        @Test
        @DisplayName("should return empty list when all quotes have attributions")
        void shouldReturnEmptyWhenAllHaveAttributions() {
            // Given
            var quote = createQuote("Quote with attribution", "Author, Source");
            var attribution = Attribution.builder()
                    .quoteId(quote.id())
                    .author("Author")
                    .source("Source")
                    .rawValue("Author, Source")
                    .build();
            attributionRepository.save(attribution);

            // When
            var result = attributionRepository.findQuoteIdsWithoutAttribution(10);

            // Then
            assertThat(result).isEmpty();
        }
    }

    @Nested
    @DisplayName("saveBatch")
    class SaveBatch {

        @Test
        @DisplayName("should save multiple attributions")
        void shouldSaveMultipleAttributions() {
            // Given
            var quote1 = createQuote("Quote 1", "Author 1, Book 1");
            var quote2 = createQuote("Quote 2", "The Bible");

            var attributions = List.of(
                    Attribution.builder()
                            .quoteId(quote1.id())
                            .author("Author 1")
                            .source("Book 1")
                            .rawValue("Author 1, Book 1")
                            .build(),
                    Attribution.builder()
                            .quoteId(quote2.id())
                            .source("The Bible")
                            .rawValue("The Bible")
                            .build());

            // When
            var results = attributionRepository.saveBatch(attributions);

            // Then
            assertThat(results).hasSize(2);
            assertThat(attributionRepository.findByQuoteId(quote1.id())).isPresent();
            assertThat(attributionRepository.findByQuoteId(quote2.id())).isPresent();
        }

        @Test
        @DisplayName("should return empty list for empty input")
        void shouldReturnEmptyListForEmptyInput() {
            // When
            var results = attributionRepository.saveBatch(List.of());

            // Then
            assertThat(results).isEmpty();
        }
    }

    Entity<UUID, Quote> createQuote(String text, String authorName) {
        return quoteRepository.save(
                Quote.builder().text(text).authorName(authorName).build());
    }
}
