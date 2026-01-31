package io.github.myersadamk.quotive.data.label;

import static io.github.myersadamk.quotive.domain.data.jooq.tables.Quote.QUOTE;
import static io.github.myersadamk.quotive.domain.data.jooq.tables.QuoteLabel.QUOTE_LABEL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.jooq.impl.DSL.field;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.repository.LabelRepository;
import io.github.myersadamk.quotive.domain.label.model.Label;
import io.github.myersadamk.quotive.test.DataJooqTest;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jooq.DSLContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

/**
 * Integration tests for LabelRepository verifying label catalog operations
 * against real PostgreSQL with Flyway migrations.
 *
 * <p>Validates the jOOQ record mapper works correctly with timestamp columns.
 */
@DataJooqTest
@DisplayName("LabelRepository Integration Tests")
@Import(LabelRepository.class)
class LabelRepositoryTest {

    @Autowired
    LabelRepository labelRepository;

    @Autowired
    DSLContext dsl;

    @Test
    @DisplayName("Should verify seed labels loaded from V5 migration")
    void shouldHaveSeedLabels() {
        // When
        long count = labelRepository.count();

        // Then - V5__seed_labels.sql loads labels
        assertThat(count).isGreaterThan(0);
    }

    @Test
    @DisplayName("Should save and retrieve label with correct mapper")
    void shouldSaveAndRetrieveLabel() {
        // Given
        Label content = Label.builder()
                .key("test.mapper-validation")
                .displayName("Mapper Validation")
                .category("test")
                .build();

        // When
        Entity<UUID, Label> saved = labelRepository.save(content);

        // Then - mapper should handle timestamp columns added in V7
        assertThat(saved).isNotNull();
        assertThat(saved.id()).isNotNull();
        assertThat(saved.data().key()).isEqualTo("test.mapper-validation");
        assertThat(saved.data().displayName()).isEqualTo("Mapper Validation");
        assertThat(saved.data().category()).isEqualTo("test");

        // Metadata should have actual database-generated timestamps
        assertThat(saved.metadata().createdAt()).isNotNull().isAfter(Instant.EPOCH);
        assertThat(saved.metadata().updatedAt()).isNotNull().isAfter(Instant.EPOCH);
        assertThat(saved.metadata().isActive()).isTrue();
    }

    @Test
    @DisplayName("Should find label by ID using mapper")
    void shouldFindLabelById() {
        // Given
        Label content = Label.builder()
                .key("test.findbyid")
                .displayName("Find By ID Test")
                .category("test")
                .build();
        Entity<UUID, Label> saved = labelRepository.save(content);

        // When
        Optional<Entity<UUID, Label>> found = labelRepository.findById(saved.id());

        // Then - mapper should successfully map the result
        assertThat(found).isPresent();
        assertThat(found.get().data().key()).isEqualTo("test.findbyid");
        assertThat(found.get().metadata().isActive()).isTrue();
    }

    @Test
    @DisplayName("Should find label by key and category")
    void shouldFindLabelByKeyAndCategory() {
        // Given
        Label content = Label.builder()
                .key("test.bykeycat")
                .displayName("By Key Category")
                .category("test")
                .build();
        labelRepository.save(content);

        // When
        Optional<Entity<UUID, Label>> found = labelRepository.findByKeyAndCategory("test.bykeycat", "test");

        // Then
        assertThat(found).isPresent();
        assertThat(found.get().data().displayName()).isEqualTo("By Key Category");
    }

    @Test
    @DisplayName("Should list labels by category")
    void shouldListLabelsByCategory() {
        // Given - insert test labels
        labelRepository.save(Label.builder()
                .key("test.cat1")
                .displayName("Category 1")
                .category("test")
                .build());
        labelRepository.save(Label.builder()
                .key("test.cat2")
                .displayName("Category 2")
                .category("test")
                .build());

        // When
        List<Entity<UUID, Label>> testLabels = labelRepository.findByCategory("test");

        // Then
        assertThat(testLabels).hasSizeGreaterThanOrEqualTo(2);
        assertThat(testLabels).allMatch(l -> l.data().category().equals("test"));
        assertThat(testLabels).allMatch(l -> l.metadata().isActive());
    }

    @Test
    @DisplayName("Should list all labels with working mapper")
    void shouldListAllLabels() {
        // Given - some labels should exist from seeds

        // When
        List<Entity<UUID, Label>> allLabels = labelRepository.findAll();

        // Then - mapper should work for all rows
        assertThat(allLabels).isNotEmpty();
        assertThat(allLabels).allMatch(l -> l.id() != null);
        assertThat(allLabels).allMatch(l -> l.data().key() != null);
        assertThat(allLabels).allMatch(l -> l.metadata().isActive());
    }

    @Test
    @DisplayName("Should upsert label on conflict")
    void shouldUpdateOnConflict() {
        // Given
        Label content1 = Label.builder()
                .key("test.upsert")
                .displayName("Original")
                .category("test")
                .build();
        Entity<UUID, Label> label1 = labelRepository.save(content1);

        // When - save again with same key/category but different display name
        Label content2 = Label.builder()
                .key("test.upsert")
                .displayName("Updated")
                .category("test")
                .build();
        Entity<UUID, Label> label2 = labelRepository.save(content2);

        // Then - should return same ID with updated display name
        assertThat(label1.id()).isEqualTo(label2.id());
        assertThat(label2.data().displayName()).isEqualTo("Updated");
    }

    @Test
    @DisplayName("Should find labels by quote IDs with edge data (confidence and rationale)")
    void shouldFindLabelsByQuoteIdsWithEdgeData() {
        // Given: Create test labels
        Label moodLabel = Label.builder()
                .key("test.calm")
                .displayName("Calm")
                .category("test")
                .build();
        Entity<UUID, Label> savedMoodLabel = labelRepository.save(moodLabel);

        Label topicLabel = Label.builder()
                .key("test.wisdom")
                .displayName("Wisdom")
                .category("test")
                .build();
        Entity<UUID, Label> savedTopicLabel = labelRepository.save(topicLabel);

        // Create test quotes
        UUID quoteId1 = UUID.randomUUID();
        UUID quoteId2 = UUID.randomUUID();
        String quoteText1 = "Test quote 1 - " + UUID.randomUUID();
        String quoteText2 = "Test quote 2 - " + UUID.randomUUID();

        // Insert quotes into database using jOOQ with digest function for text_sha256
        dsl.insertInto(QUOTE)
                .set(QUOTE.ID, quoteId1)
                .set(QUOTE.TEXT, quoteText1)
                .set(
                        QUOTE.TEXT_SHA256,
                        field("encode(digest(lower(btrim({0})), 'sha256'), 'hex')", String.class, quoteText1))
                .set(QUOTE.AUTHOR_NAME, "Author 1")
                .execute();

        dsl.insertInto(QUOTE)
                .set(QUOTE.ID, quoteId2)
                .set(QUOTE.TEXT, quoteText2)
                .set(
                        QUOTE.TEXT_SHA256,
                        field("encode(digest(lower(btrim({0})), 'sha256'), 'hex')", String.class, quoteText2))
                .set(QUOTE.AUTHOR_NAME, "Author 2")
                .execute();

        // Create quote-label edges with confidence and rationale using jOOQ
        dsl.insertInto(QUOTE_LABEL)
                .set(QUOTE_LABEL.QUOTE_ID, quoteId1)
                .set(QUOTE_LABEL.LABEL_ID, savedMoodLabel.id())
                .set(QUOTE_LABEL.MODEL_NAME, "test-model")
                .set(QUOTE_LABEL.MODEL_VERSION, "1.0")
                .set(QUOTE_LABEL.CONFIDENCE, 0.92f)
                .set(QUOTE_LABEL.RATIONALE, "The quote has a calm tone")
                .execute();

        dsl.insertInto(QUOTE_LABEL)
                .set(QUOTE_LABEL.QUOTE_ID, quoteId1)
                .set(QUOTE_LABEL.LABEL_ID, savedTopicLabel.id())
                .set(QUOTE_LABEL.MODEL_NAME, "test-model")
                .set(QUOTE_LABEL.MODEL_VERSION, "1.0")
                .set(QUOTE_LABEL.CONFIDENCE, 0.88f)
                .set(QUOTE_LABEL.RATIONALE, "The quote expresses wisdom")
                .execute();

        dsl.insertInto(QUOTE_LABEL)
                .set(QUOTE_LABEL.QUOTE_ID, quoteId2)
                .set(QUOTE_LABEL.LABEL_ID, savedTopicLabel.id())
                .set(QUOTE_LABEL.MODEL_NAME, "test-model")
                .set(QUOTE_LABEL.MODEL_VERSION, "1.0")
                .set(QUOTE_LABEL.CONFIDENCE, 0.95f)
                .set(QUOTE_LABEL.RATIONALE, "Deep wisdom shown here")
                .execute();

        // When: Load labels with edge data
        var result = labelRepository.findLabelsByQuoteIdsWithEdgeData(List.of(quoteId1, quoteId2));

        // Then: Should return labels grouped by quote with confidence and rationale
        assertThat(result).containsKeys(quoteId1, quoteId2);

        // Verify quote 1 has 2 labels
        List<Entity<UUID, Label>> quote1Labels = result.get(quoteId1);
        assertThat(quote1Labels).hasSize(2);

        // Find and verify the calm label with edge data
        var calmLabel = quote1Labels.stream()
                .filter(l -> l.data().key().equals("test.calm"))
                .findFirst()
                .orElseThrow();

        assertThat(calmLabel.id()).isEqualTo(savedMoodLabel.id());
        assertThat(calmLabel.data().key()).isEqualTo("test.calm");
        assertThat(calmLabel.data().displayName()).isEqualTo("Calm");
        assertThat(calmLabel.data().category()).isEqualTo("test");
        assertThat(calmLabel.data().confidence()).isEqualTo(0.92f);
        assertThat(calmLabel.data().rationale()).isEqualTo("The quote has a calm tone");

        // Find and verify the wisdom label with edge data
        var wisdomLabel = quote1Labels.stream()
                .filter(l -> l.data().key().equals("test.wisdom"))
                .findFirst()
                .orElseThrow();

        assertThat(wisdomLabel.id()).isEqualTo(savedTopicLabel.id());
        assertThat(wisdomLabel.data().confidence()).isEqualTo(0.88f);
        assertThat(wisdomLabel.data().rationale()).isEqualTo("The quote expresses wisdom");

        // Verify quote 2 has 1 label
        List<Entity<UUID, Label>> quote2Labels = result.get(quoteId2);
        assertThat(quote2Labels).hasSize(1);

        var quote2Wisdom = quote2Labels.get(0);
        assertThat(quote2Wisdom.data().key()).isEqualTo("test.wisdom");
        assertThat(quote2Wisdom.data().confidence()).isEqualTo(0.95f);
        assertThat(quote2Wisdom.data().rationale()).isEqualTo("Deep wisdom shown here");
    }

    @Test
    @DisplayName("Should return empty map for quotes with no labels")
    void shouldReturnEmptyMapForQuotesWithNoLabels() {
        // Given: A quote ID that has no labels
        UUID quoteId = UUID.randomUUID();

        // When
        var result = labelRepository.findLabelsByQuoteIdsWithEdgeData(List.of(quoteId));

        // Then: Should return empty map
        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("Should handle empty quote ID list")
    void shouldHandleEmptyQuoteIdList() {
        // When
        var result = labelRepository.findLabelsByQuoteIdsWithEdgeData(List.of());

        // Then
        assertThat(result).isEmpty();
    }
}
