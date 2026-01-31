package io.github.myersadamk.quotive.data.repository;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.domain.quote.QuoteDeduplicationService;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import io.github.myersadamk.quotive.domain.user.UserFeedback;
import io.github.myersadamk.quotive.domain.user.UserProfile;
import io.github.myersadamk.quotive.test.DataJooqTest;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

@DataJooqTest
@Import({UserFeedbackRepository.class, UserRepository.class, QuoteRepository.class, QuoteDeduplicationService.class})
@DisplayName("UserFeedbackRepository")
class UserFeedbackRepositoryTest {

    @Autowired
    UserFeedbackRepository userFeedbackRepository;

    @Autowired
    UserRepository userRepository;

    @Autowired
    QuoteRepository quoteRepository;

    Entity<UUID, UserProfile> testUser;
    Entity<UUID, Quote> testQuote;

    @BeforeEach
    void setUp() {
        testUser = userRepository.save(
                UserProfile.builder().externalRef("test|user1").build());
        testQuote = quoteRepository.save(
                Quote.builder().text("Test quote").authorName("Test Author").build());
    }

    @Nested
    @DisplayName("save")
    class Save {

        @Test
        @DisplayName("should save new feedback")
        void shouldSaveNewFeedback() {
            // Given
            var feedback = UserFeedback.builder()
                    .userId(testUser.id())
                    .quoteId(testQuote.id())
                    .event("like")
                    .strength(1.0f)
                    .build();

            // When
            var saved = userFeedbackRepository.save(feedback);

            // Then
            assertThat(saved.userId()).isEqualTo(testUser.id());
            assertThat(saved.quoteId()).isEqualTo(testQuote.id());
            assertThat(saved.event()).isEqualTo("like");
            assertThat(saved.strength()).isEqualTo(1.0f);
            assertThat(saved.createdAt()).isNotNull();
        }

        @Test
        @DisplayName("should upsert existing feedback")
        void shouldUpsertExistingFeedback() {
            // Given: existing feedback
            var feedback = UserFeedback.builder()
                    .userId(testUser.id())
                    .quoteId(testQuote.id())
                    .event("like")
                    .strength(1.0f)
                    .build();
            userFeedbackRepository.save(feedback);

            // When: save again with same key but different strength
            var updated = UserFeedback.builder()
                    .userId(testUser.id())
                    .quoteId(testQuote.id())
                    .event("like")
                    .strength(2.0f)
                    .build();
            var result = userFeedbackRepository.save(updated);

            // Then: strength should be updated
            assertThat(result.strength()).isEqualTo(2.0f);
        }
    }

    @Nested
    @DisplayName("find")
    class Find {

        @Test
        @DisplayName("should return feedback when exists")
        void shouldReturnFeedbackWhenExists() {
            // Given: existing feedback
            var feedback = UserFeedback.builder()
                    .userId(testUser.id())
                    .quoteId(testQuote.id())
                    .event("like")
                    .strength(1.5f)
                    .build();
            userFeedbackRepository.save(feedback);

            // When
            var result = userFeedbackRepository.find(testUser.id(), testQuote.id(), "like");

            // Then
            assertThat(result).isPresent();
            assertThat(result.get().userId()).isEqualTo(testUser.id());
            assertThat(result.get().quoteId()).isEqualTo(testQuote.id());
            assertThat(result.get().event()).isEqualTo("like");
            assertThat(result.get().strength()).isEqualTo(1.5f);
        }

        @Test
        @DisplayName("should return empty when not exists")
        void shouldReturnEmptyWhenNotExists() {
            // Given: no feedback exists

            // When
            var result = userFeedbackRepository.find(testUser.id(), testQuote.id(), "like");

            // Then
            assertThat(result).isEmpty();
        }
    }
}
