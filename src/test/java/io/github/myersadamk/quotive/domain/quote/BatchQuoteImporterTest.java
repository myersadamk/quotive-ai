package io.github.myersadamk.quotive.domain.quote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.lenient;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.data.parse.MultipartCsvParser;
import io.github.myersadamk.quotive.data.repository.AuthorRepository;
import io.github.myersadamk.quotive.data.repository.QuoteRepository;
import io.github.myersadamk.quotive.domain.quote.model.Author;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

/**
 * Unit tests for BatchQuoteImporter.
 *
 * <p>Tests verify the CSV import workflow including parsing and persistence.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("BatchQuoteImporter Unit Tests")
class BatchQuoteImporterTest {

    @Mock
    private QuoteRepository quoteRepository;

    @Mock
    private AuthorRepository authorRepository;

    @Mock
    private MultipartCsvParser multipartCsvParser;

    @InjectMocks
    private BatchQuoteImporter importer;

    private MockMultipartFile testFile;
    private List<Quote> testQuotes;
    private List<Entity<UUID, Quote>> testEntities;

    @BeforeEach
    void setUp() {
        testFile = new MockMultipartFile(
                "file",
                "quotes.csv",
                "text/csv",
                "text,authorName\n\"Test\",\"Author\"".getBytes(StandardCharsets.UTF_8));

        testQuotes = List.of(
                Quote.builder()
                        .text("To be or not to be")
                        .authorName("William Shakespeare")
                        .build(),
                Quote.builder()
                        .text("I think therefore I am")
                        .authorName("René Descartes")
                        .build());

        var metadata = EntityMetadata.builder().build();
        testEntities = List.of(
                new Entity<>(UUID.randomUUID(), testQuotes.get(0), metadata),
                new Entity<>(UUID.randomUUID(), testQuotes.get(1), metadata));

        // Stub author repository to return mock authors (lenient for tests that don't use it)
        lenient().when(authorRepository.findByName(anyString())).thenReturn(Optional.empty());
        lenient().when(authorRepository.save(any(Author.class))).thenAnswer(invocation -> {
            Author author = invocation.getArgument(0);
            return new Entity<>(
                    UUID.randomUUID(),
                    author,
                    EntityMetadata.builder()
                            .createdAt(Instant.now())
                            .updatedAt(Instant.now())
                            .isActive(true)
                            .build());
        });
        lenient().doNothing().when(authorRepository).linkQuoteToAuthor(any(UUID.class), any(UUID.class));
    }

    @Nested
    @DisplayName("importFromMultipartCsv")
    class ImportFromMultipartCsv {

        @Test
        @DisplayName("should successfully import all quotes from CSV")
        void shouldImportAllQuotes() {
            // Given
            when(multipartCsvParser.parse(testFile)).thenReturn(testQuotes);
            when(quoteRepository.upsert(testQuotes)).thenReturn(testEntities);

            // When
            BatchQuoteImporter.Result result = importer.importFromMultipartCsv(testFile);

            // Then
            assertThat(result.inserted()).isEqualTo(2);
            assertThat(result.failed()).isZero();
            verify(multipartCsvParser).parse(testFile);
            verify(quoteRepository).upsert(testQuotes);
        }

        @Test
        @DisplayName("should handle partial import failures")
        void shouldHandlePartialFailures() {
            // Given
            when(multipartCsvParser.parse(testFile)).thenReturn(testQuotes);
            // Only one entity returned (one failed to upsert)
            when(quoteRepository.upsert(testQuotes)).thenReturn(List.of(testEntities.get(0)));

            // When
            BatchQuoteImporter.Result result = importer.importFromMultipartCsv(testFile);

            // Then
            assertThat(result.inserted()).isEqualTo(1);
            assertThat(result.failed()).isEqualTo(1);
            verify(multipartCsvParser).parse(testFile);
            verify(quoteRepository).upsert(testQuotes);
        }

        @Test
        @DisplayName("should handle empty CSV file")
        void shouldHandleEmptyCsv() {
            // Given
            when(multipartCsvParser.parse(testFile)).thenReturn(List.of());
            when(quoteRepository.upsert(List.of())).thenReturn(List.of());

            // When
            BatchQuoteImporter.Result result = importer.importFromMultipartCsv(testFile);

            // Then
            assertThat(result.inserted()).isZero();
            assertThat(result.failed()).isZero();
            verify(multipartCsvParser).parse(testFile);
            verify(quoteRepository).upsert(List.of());
        }

        @Test
        @DisplayName("should report all as failed when repository returns empty")
        void shouldReportAllFailedWhenRepositoryReturnsEmpty() {
            // Given
            when(multipartCsvParser.parse(testFile)).thenReturn(testQuotes);
            when(quoteRepository.upsert(testQuotes)).thenReturn(List.of());

            // When
            BatchQuoteImporter.Result result = importer.importFromMultipartCsv(testFile);

            // Then
            assertThat(result.inserted()).isZero();
            assertThat(result.failed()).isEqualTo(2);
            verify(multipartCsvParser).parse(testFile);
            verify(quoteRepository).upsert(testQuotes);
        }

        @Test
        @DisplayName("should handle more entities returned than input quotes")
        void shouldHandleMoreEntitiesThanInput() {
            // Given - edge case where repository returns more entities (shouldn't happen, but defensive)
            when(multipartCsvParser.parse(testFile)).thenReturn(List.of(testQuotes.get(0)));
            var singleQuoteList = List.of(testQuotes.get(0));
            when(quoteRepository.upsert(singleQuoteList)).thenReturn(testEntities); // 2 entities

            // When
            BatchQuoteImporter.Result result = importer.importFromMultipartCsv(testFile);

            // Then
            assertThat(result.inserted()).isEqualTo(2);
            assertThat(result.failed()).isZero(); // Math.max(0, 1-2) = 0
            verify(quoteRepository).upsert(singleQuoteList);
        }
    }

    @Nested
    @DisplayName("Result record")
    class ResultRecord {

        @Test
        @DisplayName("should create result with correct values")
        void shouldCreateResultWithCorrectValues() {
            // When
            var result = new BatchQuoteImporter.Result(10, 2, 5, 10);

            // Then
            assertThat(result.inserted()).isEqualTo(10);
            assertThat(result.failed()).isEqualTo(2);
            assertThat(result.authorsCreated()).isEqualTo(5);
            assertThat(result.authorsLinked()).isEqualTo(10);
        }

        @Test
        @DisplayName("should be immutable record")
        void shouldBeImmutableRecord() {
            // When
            var result1 = new BatchQuoteImporter.Result(5, 1, 3, 5);
            var result2 = new BatchQuoteImporter.Result(5, 1, 3, 5);

            // Then - records with same values are equal
            assertThat(result1).isEqualTo(result2);
            assertThat(result1.hashCode()).isEqualTo(result2.hashCode());
        }
    }
}
