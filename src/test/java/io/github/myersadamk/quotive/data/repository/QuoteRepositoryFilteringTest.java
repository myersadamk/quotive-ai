package io.github.myersadamk.quotive.data.repository;

import static io.github.myersadamk.quotive.data.entity.LabelTestBuilder.aDomainLabel;
import static io.github.myersadamk.quotive.data.entity.LabelTestBuilder.aMoodLabel;
import static io.github.myersadamk.quotive.data.entity.LabelTestBuilder.aTopicLabel;
import static io.github.myersadamk.quotive.data.entity.QuoteAndLabelEdgeTestBuilder.aQuoteAndLabelAssessment;
import static io.github.myersadamk.quotive.data.entity.QuoteTestBuilder.aQuote;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.myersadamk.quotive.api.adapter.rest.model.ExportQuotesRequest.LabelExclusion;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.domain.label.model.Label;
import io.github.myersadamk.quotive.domain.quote.QuoteDeduplicationService;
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
@DisplayName("QuoteRepository.findLabeledQuotesWithFilters")
@Import({QuoteRepository.class, LabelRepository.class, LabelAssessmentRepository.class, QuoteDeduplicationService.class
})
class QuoteRepositoryFilteringTest {

    @Autowired
    QuoteRepository quoteRepository;

    @Autowired
    LabelRepository labelRepository;

    @Autowired
    LabelAssessmentRepository labelAssessmentRepository;

    // Quotes
    Entity<UUID, Quote> shortQuoteMoodOnly;
    Entity<UUID, Quote> longQuoteMoodOnly;
    Entity<UUID, Quote> quoteMoodAndTopic;
    Entity<UUID, Quote> quoteDomainLiterature;

    // Labels
    Entity<UUID, Label> moodCalmLabel;
    Entity<UUID, Label> topicCourageLabel;
    Entity<UUID, Label> domainLitLabel;

    @BeforeEach
    void setUp() {
        // Create quotes
        shortQuoteMoodOnly = quoteRepository.save(
                aQuote().text("Short calm").authorName("Author").build());
        longQuoteMoodOnly =
                quoteRepository.save(aQuote().text("This is a much longer quote that exceeds fifty characters easily")
                        .authorName("Author")
                        .build());
        quoteMoodAndTopic = quoteRepository.save(
                aQuote().text("Mood and topic").authorName("Author").build());
        quoteDomainLiterature = quoteRepository.save(
                aQuote().text("Literature quote").authorName("Author").build());

        // Create labels
        moodCalmLabel = labelRepository.save(aMoodLabel("calm").build());
        topicCourageLabel = labelRepository.save(aTopicLabel("courage").build());
        domainLitLabel = labelRepository.save(aDomainLabel("literature").build());

        // Link labels
        labelAssessmentRepository.save(aQuoteAndLabelAssessment(shortQuoteMoodOnly.id(), moodCalmLabel.id())
                .build());
        labelAssessmentRepository.save(aQuoteAndLabelAssessment(longQuoteMoodOnly.id(), moodCalmLabel.id())
                .build());
        labelAssessmentRepository.save(aQuoteAndLabelAssessment(quoteMoodAndTopic.id(), moodCalmLabel.id())
                .build());
        labelAssessmentRepository.save(aQuoteAndLabelAssessment(quoteMoodAndTopic.id(), topicCourageLabel.id())
                .build());
        labelAssessmentRepository.save(aQuoteAndLabelAssessment(quoteDomainLiterature.id(), domainLitLabel.id())
                .build());
    }

    @Nested
    @DisplayName("maxCharacterCount filter")
    class MaxCharacterCountFilter {

        @Test
        @DisplayName("should exclude quotes longer than maxCharacterCount")
        void shouldExcludeLongQuotes() {
            // When - filter to quotes <= 20 chars
            var results = quoteRepository.findLabeledQuotesWithFilters(100, 0, 20, List.of(), List.of());

            // Then - only short quotes returned
            assertThat(results).hasSize(3);
            assertThat(results).extracting(Entity::id).doesNotContain(longQuoteMoodOnly.id());
        }

        @Test
        @DisplayName("should return all quotes when maxCharacterCount is null")
        void shouldReturnAllWhenNoLimit() {
            var results = quoteRepository.findLabeledQuotesWithFilters(100, 0, null, List.of(), List.of());

            assertThat(results).hasSize(4);
        }
    }

    @Nested
    @DisplayName("includePillars filter")
    class IncludePillarsFilter {

        @Test
        @DisplayName("should return only quotes with all included pillars")
        void shouldRequireAllPillars() {
            // When - require both mood AND topic
            var results =
                    quoteRepository.findLabeledQuotesWithFilters(100, 0, null, List.of("mood", "topic"), List.of());

            // Then - only quoteMoodAndTopic has both
            assertThat(results).hasSize(1);
            assertThat(results.get(0).id()).isEqualTo(quoteMoodAndTopic.id());
        }

        @Test
        @DisplayName("should return quotes with single pillar when one pillar specified")
        void shouldFilterBySinglePillar() {
            // When - require only mood
            var results = quoteRepository.findLabeledQuotesWithFilters(100, 0, null, List.of("mood"), List.of());

            // Then - 3 quotes have mood labels
            assertThat(results).hasSize(3);
            assertThat(results)
                    .extracting(Entity::id)
                    .containsExactlyInAnyOrder(shortQuoteMoodOnly.id(), longQuoteMoodOnly.id(), quoteMoodAndTopic.id());
        }

        @Test
        @DisplayName("should return all labeled quotes when includePillars is empty")
        void shouldReturnAllWhenNoPillarsSpecified() {
            var results = quoteRepository.findLabeledQuotesWithFilters(100, 0, null, List.of(), List.of());

            assertThat(results).hasSize(4);
        }
    }

    @Nested
    @DisplayName("excludeLabels filter")
    class ExcludeLabelsFilter {

        @Test
        @DisplayName("should exclude quotes with specific labels")
        void shouldExcludeSpecificLabels() {
            // When - exclude domain.literature
            var exclusions = List.of(new LabelExclusion("domain", List.of("literature")));
            var results = quoteRepository.findLabeledQuotesWithFilters(100, 0, null, List.of(), exclusions);

            // Then - quoteDomainLiterature excluded
            assertThat(results).hasSize(3);
            assertThat(results).extracting(Entity::id).doesNotContain(quoteDomainLiterature.id());
        }

        @Test
        @DisplayName("should handle multiple exclusions")
        void shouldHandleMultipleExclusions() {
            // When - exclude domain.literature AND mood.calm
            var exclusions = List.of(
                    new LabelExclusion("domain", List.of("literature")), new LabelExclusion("mood", List.of("calm")));
            var results = quoteRepository.findLabeledQuotesWithFilters(100, 0, null, List.of(), exclusions);

            // Then - all quotes with domain.literature OR mood.calm excluded
            assertThat(results).isEmpty();
        }
    }

    @Nested
    @DisplayName("combined filters")
    class CombinedFilters {

        @Test
        @DisplayName("should apply all filters together")
        void shouldApplyAllFilters() {
            // When - max 20 chars, require mood, exclude domain.literature
            var exclusions = List.of(new LabelExclusion("domain", List.of("literature")));
            var results = quoteRepository.findLabeledQuotesWithFilters(100, 0, 20, List.of("mood"), exclusions);

            // Then - short + has mood + not domain.literature
            assertThat(results).hasSize(2);
            assertThat(results)
                    .extracting(Entity::id)
                    .containsExactlyInAnyOrder(shortQuoteMoodOnly.id(), quoteMoodAndTopic.id());
        }
    }
}
