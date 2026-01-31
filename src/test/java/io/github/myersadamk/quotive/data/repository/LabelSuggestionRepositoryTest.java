package io.github.myersadamk.quotive.data.repository;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.myersadamk.quotive.domain.quote.QuoteDeduplicationService;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import io.github.myersadamk.quotive.test.DataJooqTest;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

@DataJooqTest
@Import({LabelSuggestionRepository.class, QuoteRepository.class, QuoteDeduplicationService.class})
class LabelSuggestionRepositoryTest {

    @Autowired
    LabelSuggestionRepository repository;

    @Autowired
    QuoteRepository quoteRepository;

    UUID quoteId;

    @BeforeEach
    void setUp() {
        var quote = Quote.builder()
                .text("Test quote for suggestions")
                .authorName("Test Author")
                .build();
        quoteId = quoteRepository.save(quote).id();
    }

    @Nested
    class Save {

        @Test
        void shouldSaveSuggestionAndReturnWithId() {
            var suggestion = repository.save(quoteId, "mood", "tranquil");

            assertThat(suggestion.id()).isNotNull();
            assertThat(suggestion.quoteId()).isEqualTo(quoteId);
            assertThat(suggestion.pillar()).isEqualTo("mood");
            assertThat(suggestion.suggestedValue()).isEqualTo("tranquil");
            assertThat(suggestion.createdAt()).isNotNull();
        }

        @Test
        void shouldAllowDuplicateSuggestionsForSameQuote() {
            var first = repository.save(quoteId, "mood", "tranquil");
            var second = repository.save(quoteId, "mood", "tranquil");

            assertThat(first.id()).isNotEqualTo(second.id());
        }
    }

    @Nested
    class FindByPillar {

        @Test
        void shouldReturnSuggestionsForPillar() {
            repository.save(quoteId, "mood", "tranquil");
            repository.save(quoteId, "mood", "serene");
            repository.save(quoteId, "tone", "meditative");

            var moodSuggestions = repository.findByPillar("mood");

            assertThat(moodSuggestions).hasSize(2);
            assertThat(moodSuggestions).extracting("suggestedValue").containsExactlyInAnyOrder("tranquil", "serene");
        }

        @Test
        void shouldReturnEmptyListForUnknownPillar() {
            var suggestions = repository.findByPillar("nonexistent");

            assertThat(suggestions).isEmpty();
        }
    }

    @Nested
    class CountByPillarAndValue {

        @Test
        void shouldCountOccurrencesOfSuggestedValue() {
            repository.save(quoteId, "mood", "tranquil");
            repository.save(quoteId, "mood", "tranquil");
            repository.save(quoteId, "mood", "serene");

            var count = repository.countByPillarAndValue("mood", "tranquil");

            assertThat(count).isEqualTo(2);
        }
    }
}
