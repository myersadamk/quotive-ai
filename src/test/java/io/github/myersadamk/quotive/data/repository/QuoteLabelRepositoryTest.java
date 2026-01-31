package io.github.myersadamk.quotive.data.repository;

import static io.github.myersadamk.quotive.data.entity.LabelTestBuilder.aMoodLabel;
import static io.github.myersadamk.quotive.data.entity.QuoteAndLabelEdgeTestBuilder.aQuoteAndLabelAssessment;
import static io.github.myersadamk.quotive.data.entity.QuoteTestBuilder.aQuote;
import static io.github.myersadamk.quotive.data.entity.QuoteTestBuilder.aQuoteByRumi;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.domain.label.model.Label;
import io.github.myersadamk.quotive.domain.quote.QuoteDeduplicationService;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import io.github.myersadamk.quotive.test.DataJooqTest;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

/**
 * Integration tests for QuoteLabelRepository verifying bulk quote-label operations
 * needed for label merge functionality.
 */
@DataJooqTest
@DisplayName("QuoteLabelRepository")
@Import({
    QuoteLabelRepository.class,
    QuoteRepository.class,
    LabelRepository.class,
    LabelAssessmentRepository.class,
    QuoteDeduplicationService.class
})
class QuoteLabelRepositoryTest {

    @Autowired
    QuoteLabelRepository quoteLabelRepository;

    @Autowired
    QuoteRepository quoteRepository;

    @Autowired
    LabelRepository labelRepository;

    @Autowired
    LabelAssessmentRepository labelAssessmentRepository;

    Entity<UUID, Quote> quote1;
    Entity<UUID, Quote> quote2;
    Entity<UUID, Quote> quote3;
    Entity<UUID, Label> duplicateLabel;
    Entity<UUID, Label> canonicalLabel;

    @BeforeEach
    void setUp() {
        // Create test quotes
        quote1 = quoteRepository.save(aQuoteByRumi().build());
        quote2 = quoteRepository.save(
                aQuote().text("To be or not to be").authorName("Shakespeare").build());
        quote3 = quoteRepository.save(aQuote().text("Another quote").build());

        // Create labels: duplicate and canonical
        duplicateLabel = labelRepository.save(aMoodLabel("hopeful").build());
        canonicalLabel = labelRepository.save(aMoodLabel("optimistic").build());
    }

    @Nested
    @DisplayName("reassignQuotes")
    class ReassignQuotes {

        @Test
        @DisplayName("should reassign quotes from duplicate to canonical label")
        void shouldReassignQuotes() {
            // Given - quotes linked to duplicate label
            labelAssessmentRepository.save(
                    aQuoteAndLabelAssessment(quote1.id(), duplicateLabel.id()).build());
            labelAssessmentRepository.save(
                    aQuoteAndLabelAssessment(quote2.id(), duplicateLabel.id()).build());

            // When
            int reassigned = quoteLabelRepository.reassignQuotes(duplicateLabel.id(), canonicalLabel.id());

            // Then
            assertThat(reassigned).isEqualTo(2);
            assertThat(quoteLabelRepository.countByLabelId(canonicalLabel.id())).isEqualTo(2);
            assertThat(quoteLabelRepository.countByLabelId(duplicateLabel.id())).isEqualTo(2); // originals still exist
        }

        @Test
        @DisplayName("should skip quotes already assigned to canonical label")
        void shouldSkipAlreadyAssigned() {
            // Given - quote1 has both labels, quote2 only has duplicate
            labelAssessmentRepository.save(
                    aQuoteAndLabelAssessment(quote1.id(), duplicateLabel.id()).build());
            labelAssessmentRepository.save(
                    aQuoteAndLabelAssessment(quote1.id(), canonicalLabel.id()).build());
            labelAssessmentRepository.save(
                    aQuoteAndLabelAssessment(quote2.id(), duplicateLabel.id()).build());

            // When
            int reassigned = quoteLabelRepository.reassignQuotes(duplicateLabel.id(), canonicalLabel.id());

            // Then - only quote2 should be reassigned (quote1 already has canonical)
            assertThat(reassigned).isEqualTo(1);
            assertThat(quoteLabelRepository.countByLabelId(canonicalLabel.id())).isEqualTo(2);
        }

        @Test
        @DisplayName("should return 0 when no quotes to reassign")
        void shouldReturnZeroWhenNoQuotes() {
            // Given - no quotes linked to duplicate label

            // When
            int reassigned = quoteLabelRepository.reassignQuotes(duplicateLabel.id(), canonicalLabel.id());

            // Then
            assertThat(reassigned).isEqualTo(0);
        }
    }

    @Nested
    @DisplayName("deleteByLabelId")
    class DeleteByLabelId {

        @Test
        @DisplayName("should delete all quote-label associations for a label")
        void shouldDeleteAssociations() {
            // Given - multiple quotes linked to label
            labelAssessmentRepository.save(
                    aQuoteAndLabelAssessment(quote1.id(), duplicateLabel.id()).build());
            labelAssessmentRepository.save(
                    aQuoteAndLabelAssessment(quote2.id(), duplicateLabel.id()).build());
            labelAssessmentRepository.save(
                    aQuoteAndLabelAssessment(quote3.id(), duplicateLabel.id()).build());

            // When
            int deleted = quoteLabelRepository.deleteByLabelId(duplicateLabel.id());

            // Then
            assertThat(deleted).isEqualTo(3);
            assertThat(quoteLabelRepository.countByLabelId(duplicateLabel.id())).isEqualTo(0);
        }

        @Test
        @DisplayName("should return 0 when no associations exist")
        void shouldReturnZeroWhenNoAssociations() {
            // Given - no quotes linked to label

            // When
            int deleted = quoteLabelRepository.deleteByLabelId(duplicateLabel.id());

            // Then
            assertThat(deleted).isEqualTo(0);
        }
    }

    @Nested
    @DisplayName("countByLabelId")
    class CountByLabelId {

        @Test
        @DisplayName("should count quotes associated with a label")
        void shouldCountAssociations() {
            // Given
            labelAssessmentRepository.save(
                    aQuoteAndLabelAssessment(quote1.id(), duplicateLabel.id()).build());
            labelAssessmentRepository.save(
                    aQuoteAndLabelAssessment(quote2.id(), duplicateLabel.id()).build());

            // When
            long count = quoteLabelRepository.countByLabelId(duplicateLabel.id());

            // Then
            assertThat(count).isEqualTo(2);
        }

        @Test
        @DisplayName("should return 0 for label with no associations")
        void shouldReturnZeroForNoAssociations() {
            // When
            long count = quoteLabelRepository.countByLabelId(duplicateLabel.id());

            // Then
            assertThat(count).isEqualTo(0);
        }
    }
}
