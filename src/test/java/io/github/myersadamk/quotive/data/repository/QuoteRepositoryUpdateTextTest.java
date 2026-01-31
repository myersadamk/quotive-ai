package io.github.myersadamk.quotive.data.repository;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.myersadamk.quotive.domain.quote.QuoteDeduplicationService;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import io.github.myersadamk.quotive.test.DataJooqTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

@DataJooqTest
@Import({QuoteRepository.class, QuoteDeduplicationService.class})
@DisplayName("QuoteRepository.updateText")
class QuoteRepositoryUpdateTextTest {

    @Autowired
    QuoteRepository quoteRepository;

    @Test
    @DisplayName("should update quote text by ID")
    void shouldUpdateQuoteTextById() {
        // Given - create a quote
        var quote =
                Quote.builder().text("Original text").authorName("Test Author").build();
        var saved = quoteRepository.save(quote);

        // When - update the text
        quoteRepository.updateText(saved.id(), "Updated text");

        // Then - verify the text was updated
        var updated = quoteRepository.findById(saved.id());
        assertThat(updated).isPresent();
        assertThat(updated.get().data().text()).isEqualTo("Updated text");
        assertThat(updated.get().data().authorName()).isEqualTo("Test Author"); // Other fields unchanged
    }
}
