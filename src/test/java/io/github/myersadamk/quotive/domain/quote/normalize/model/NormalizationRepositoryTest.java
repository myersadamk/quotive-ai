package io.github.myersadamk.quotive.domain.quote.normalize.model;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.myersadamk.quotive.data.repository.QuoteRepository;
import io.github.myersadamk.quotive.domain.quote.QuoteDeduplicationService;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import io.github.myersadamk.quotive.domain.quote.normalize.NormalizationStatus;
import io.github.myersadamk.quotive.domain.quote.normalize.repository.NormalizationRepository;
import io.github.myersadamk.quotive.test.DataJooqTest;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

@DataJooqTest
@Import({NormalizationRepository.class, QuoteRepository.class, QuoteDeduplicationService.class})
@DisplayName("NormalizationRepository")
class NormalizationRepositoryTest {

    @Autowired
    NormalizationRepository normalizationRepository;

    @Autowired
    QuoteRepository quoteRepository;

    UUID quoteId;
    UUID runId;

    @BeforeEach
    void setUp() {
        // Create a test quote
        var quote = Quote.builder()
                .text("Test quote text")
                .authorName("Test Author")
                .build();
        var entity = quoteRepository.upsert(quote);
        quoteId = entity.id();
        runId = UUID.randomUUID();
    }

    @Nested
    @DisplayName("save")
    class Save {

        @Test
        @DisplayName("should persist correction")
        void shouldPersistCorrection() {
            var correction = NormalizedQuote.builder()
                    .runId(runId)
                    .quoteId(quoteId)
                    .originalText("original")
                    .normalizedText("corrected")
                    .changes(List.of("fixed issue"))
                    .confidence(new BigDecimal("0.95"))
                    .source("TestFilter")
                    .status(NormalizationStatus.PENDING)
                    .build();

            var saved = normalizationRepository.save(correction);

            assertThat(saved.id()).isNotNull();
            assertThat(saved.data().runId()).isEqualTo(runId);
            assertThat(saved.data().quoteId()).isEqualTo(quoteId);
            assertThat(saved.data().originalText()).isEqualTo("original");
            assertThat(saved.data().normalizedText()).isEqualTo("corrected");
            assertThat(saved.data().changes()).containsExactly("fixed issue");
            assertThat(saved.data().status()).isEqualTo(NormalizationStatus.PENDING);
        }
    }

    @Nested
    @DisplayName("findByRunId")
    class FindByRunId {

        @Test
        @DisplayName("should return normalizations for run")
        void shouldReturnnormalizationsForRun() {
            var correction1 = createCorrection(runId, quoteId, NormalizationStatus.PENDING);
            var correction2 = createCorrection(runId, quoteId, NormalizationStatus.APPLIED);
            normalizationRepository.save(correction1);
            normalizationRepository.save(correction2);

            var results = normalizationRepository.findByRunId(runId);

            assertThat(results).hasSize(2);
        }

        @Test
        @DisplayName("should return empty for unknown run")
        void shouldReturnEmptyForUnknownRun() {
            var results = normalizationRepository.findByRunId(UUID.randomUUID());

            assertThat(results).isEmpty();
        }
    }

    @Nested
    @DisplayName("findByStatus")
    class FindByStatus {

        @Test
        @DisplayName("should filter by status")
        void shouldFilterByStatus() {
            var pending = createCorrection(runId, quoteId, NormalizationStatus.PENDING);
            var applied = createCorrection(runId, quoteId, NormalizationStatus.APPLIED);
            normalizationRepository.save(pending);
            normalizationRepository.save(applied);

            var results = normalizationRepository.findByStatus(NormalizationStatus.PENDING);

            assertThat(results).hasSize(1);
            assertThat(results.get(0).data().status()).isEqualTo(NormalizationStatus.PENDING);
        }
    }

    @Nested
    @DisplayName("updateStatus")
    class UpdateStatus {

        @Test
        @DisplayName("should update status")
        void shouldUpdateStatus() {
            var correction = createCorrection(runId, quoteId, NormalizationStatus.PENDING);
            var saved = normalizationRepository.save(correction);

            normalizationRepository.updateStatus(saved.id(), NormalizationStatus.APPLIED);

            var updated = normalizationRepository.findById(saved.id());
            assertThat(updated).isPresent();
            assertThat(updated.get().data().status()).isEqualTo(NormalizationStatus.APPLIED);
        }
    }

    NormalizedQuote createCorrection(UUID runId, UUID quoteId, NormalizationStatus status) {
        return NormalizedQuote.builder()
                .runId(runId)
                .quoteId(quoteId)
                .originalText("original")
                .normalizedText("corrected")
                .changes(List.of("change"))
                .source("TestFilter")
                .status(status)
                .build();
    }
}
