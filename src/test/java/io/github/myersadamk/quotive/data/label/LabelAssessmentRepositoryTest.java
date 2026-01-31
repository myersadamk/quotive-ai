package io.github.myersadamk.quotive.data.label;

import static io.github.myersadamk.quotive.data.entity.LabelTestBuilder.*;
import static io.github.myersadamk.quotive.data.entity.QuoteAndLabelEdgeTestBuilder.*;
import static io.github.myersadamk.quotive.data.entity.QuoteTestBuilder.*;
import static io.github.myersadamk.quotive.domain.data.jooq.tables.Label.LABEL;
import static io.github.myersadamk.quotive.domain.data.jooq.tables.Quote.QUOTE;
import static io.github.myersadamk.quotive.domain.data.jooq.tables.QuoteLabel.QUOTE_LABEL;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.PersistedQuoteAndLabelEdge;
import io.github.myersadamk.quotive.data.repository.LabelAssessmentRepository;
import io.github.myersadamk.quotive.data.repository.LabelRepository;
import io.github.myersadamk.quotive.data.repository.QuoteRepository;
import io.github.myersadamk.quotive.domain.label.model.Label;
import io.github.myersadamk.quotive.domain.quote.QuoteDeduplicationService;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import io.github.myersadamk.quotive.test.DataJooqTest;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jooq.DSLContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

/**
 * Integration tests for LabelAssessmentRepository verifying quote-to-label linking
 * with LLM provenance metadata.
 *
 * <p>Tests reference operations from SCHEMA_FEATURE_SPEC.md section 3
 * <p>Uses test builders for fluent test metadata construction
 */
@DataJooqTest
@DisplayName("LabelAssessmentRepository Integration Tests")
@Import({LabelAssessmentRepository.class, QuoteRepository.class, LabelRepository.class, QuoteDeduplicationService.class
})
class LabelAssessmentRepositoryTest {

    @Autowired
    private LabelAssessmentRepository labelAssessmentRepository;

    @Autowired
    private QuoteRepository quoteRepository;

    @Autowired
    private LabelRepository labelRepository;

    @Autowired
    private DSLContext dsl;

    private Entity<UUID, Quote> quoteEntity;
    private UUID quoteId;
    private Entity<UUID, Label> labelEntity;

    @BeforeEach
    void setUp() {
        // Create test quote and label
        // Note: @Transactional on DataIntegrationTest handles cleanup via rollback
        quoteEntity = quoteRepository.save(aQuoteByRumi().build());
        quoteId = quoteEntity.id();
        labelEntity = labelRepository.save(aMoodLabel("inspired").build());
    }

    @Test
    @DisplayName("Should link quote to label with LLM provenance")
    void shouldLinkQuoteToLabel() {
        // When
        int rows = labelAssessmentRepository.save(aQuoteAndLabelAssessment(quoteEntity.id(), labelEntity.id())
                .modelName("ollama-llama3.1:8b")
                .modelVersion("2025-10-01")
                .confidence(0.95f)
                .rationale("Quote expresses themes of seeking and spirituality")
                .build());

        // Then
        assertThat(rows).isEqualTo(1);

        List<PersistedQuoteAndLabelEdge> labels = labelAssessmentRepository.findByQuoteId(quoteId);
        assertThat(labels).hasSize(1);

        PersistedQuoteAndLabelEdge ql = labels.get(0);
        assertThat(ql.quoteId()).isEqualTo(quoteId);
        assertThat(ql.labelId()).isEqualTo(labelEntity.id());
        assertThat(ql.modelName()).isEqualTo("ollama-llama3.1:8b");
        assertThat(ql.modelVersion()).isEqualTo("2025-10-01");
        assertThat(ql.confidence()).isEqualTo(0.95f);
        assertThat(ql.rationale()).contains("seeking");
        assertThat(ql.createdAt()).isNotNull();
    }

    @Test
    @DisplayName("Should handle duplicate link attempts (idempotent)")
    void shouldHandleDuplicateLinks() {
        // Given - first link
        labelAssessmentRepository.save(
                aQuoteAndLabelAssessmentWithRationale(quoteEntity.id(), labelEntity.id(), "Original")
                        .modelName("ollama-llama3.1:8b")
                        .modelVersion("2025-10-01")
                        .confidence(0.95f)
                        .build());

        // When - try to link again with same keys
        int rows = labelAssessmentRepository.save(
                aQuoteAndLabelAssessmentWithRationale(quoteEntity.id(), labelEntity.id(), "Updated")
                        .modelName("ollama-llama3.1:8b")
                        .modelVersion("2025-10-01")
                        .confidence(0.90f)
                        .build());

        // Then - should do nothing (ON CONFLICT DO NOTHING)
        assertThat(rows).isEqualTo(0);

        List<PersistedQuoteAndLabelEdge> labels = labelAssessmentRepository.findByQuoteId(quoteId);
        assertThat(labels).hasSize(1);
        assertThat(labels.get(0).confidence()).isEqualTo(0.95f); // original preserved
    }

    @Test
    @DisplayName("Should support multiple labels per quote")
    void shouldSupportMultipleLabelsPerQuote() {
        // Given - create additional labels
        Entity<UUID, Label> labelEntity2 =
                labelRepository.save(aTopicLabel("resilience").build());
        Entity<UUID, Label> labelEntity3 = labelRepository.save(aLabelContent()
                .key("tone.poetic")
                .displayName("Poetic")
                .category("tone")
                .build());

        // When - link multiple labels
        labelAssessmentRepository.save(aQuoteAndLabelAssessment(quoteEntity.id(), labelEntity.id())
                .modelName("model-v1")
                .modelVersion("2025-10-01")
                .confidence(0.95f)
                .build());
        labelAssessmentRepository.save(aQuoteAndLabelAssessment(quoteEntity.id(), labelEntity2.id())
                .modelName("model-v1")
                .modelVersion("2025-10-01")
                .confidence(0.88f)
                .build());
        labelAssessmentRepository.save(aQuoteAndLabelAssessment(quoteEntity.id(), labelEntity3.id())
                .modelName("model-v1")
                .modelVersion("2025-10-01")
                .confidence(0.92f)
                .build());

        // Then
        List<PersistedQuoteAndLabelEdge> labels = labelAssessmentRepository.findByQuoteId(quoteId);
        assertThat(labels).hasSize(3);
        assertThat(labels)
                .extracting(PersistedQuoteAndLabelEdge::labelId)
                .containsExactlyInAnyOrder(labelEntity.id(), labelEntity2.id(), labelEntity3.id());
    }

    @Test
    @DisplayName("Should support multiple model versions for same quote-label pair")
    void shouldSupportMultipleModelVersions() {
        // When - link with different model versions
        labelAssessmentRepository.save(aQuoteAndLabelAssessmentWithRationale(quoteEntity.id(), labelEntity.id(), "v1")
                .modelName("llama3.1:8b")
                .modelVersion("2025-10-01")
                .confidence(0.90f)
                .build());
        labelAssessmentRepository.save(aQuoteAndLabelAssessmentWithRationale(quoteEntity.id(), labelEntity.id(), "v2")
                .modelName("llama3.1:8b")
                .modelVersion("2025-11-01")
                .confidence(0.92f)
                .build());

        // Then - both should exist (different model_version in composite PK)
        List<PersistedQuoteAndLabelEdge> labels = labelAssessmentRepository.findByQuoteId(quoteId);
        assertThat(labels).hasSize(2);
        assertThat(labels)
                .extracting(PersistedQuoteAndLabelEdge::modelVersion)
                .containsExactlyInAnyOrder("2025-10-01", "2025-11-01");
    }

    @Test
    @DisplayName("Should verify join query from metadata works")
    void shouldVerifyJoinQueryFromSpec() {
        // Given - link quote to label
        labelAssessmentRepository.save(
                aQuoteAndLabelAssessment(quoteEntity.id(), labelEntity.id()).build());

        // When - execute join query using jOOQ, filtered to our test data
        List<String> results = dsl.select(QUOTE.TEXT, LABEL.KEY)
                .from(QUOTE)
                .join(QUOTE_LABEL)
                .on(QUOTE.ID.eq(QUOTE_LABEL.QUOTE_ID))
                .join(LABEL)
                .on(LABEL.ID.eq(QUOTE_LABEL.LABEL_ID))
                .where(QUOTE.ID.eq(quoteEntity.id())) // Filter to our test quote
                .fetch(record -> record.get(QUOTE.TEXT) + " -> " + record.get(LABEL.KEY));

        // Then
        assertThat(results).isNotEmpty();
        assertThat(results.get(0)).contains("What you seek").contains("mood.inspired");
    }

    @Test
    @DisplayName("Should order results by created_at DESC")
    void shouldOrderByCreatedAtDesc() {
        // Given - create labels with explicit timestamps
        Entity<UUID, Label> labelEntity2 =
                labelRepository.save(aTopicLabel("test").build());

        // Insert with explicit timestamps to ensure ordering using jOOQ
        dsl.insertInto(QUOTE_LABEL)
                .set(QUOTE_LABEL.QUOTE_ID, quoteId)
                .set(QUOTE_LABEL.LABEL_ID, labelEntity.id())
                .set(QUOTE_LABEL.MODEL_NAME, "m1")
                .set(QUOTE_LABEL.MODEL_VERSION, "v1")
                .set(QUOTE_LABEL.CONFIDENCE, 0.9f)
                .set(QUOTE_LABEL.RATIONALE, "first")
                .set(
                        QUOTE_LABEL.CREATED_AT,
                        Instant.parse("2025-01-01T10:00:00Z").atOffset(java.time.ZoneOffset.UTC))
                .execute();

        dsl.insertInto(QUOTE_LABEL)
                .set(QUOTE_LABEL.QUOTE_ID, quoteId)
                .set(QUOTE_LABEL.LABEL_ID, labelEntity2.id())
                .set(QUOTE_LABEL.MODEL_NAME, "m1")
                .set(QUOTE_LABEL.MODEL_VERSION, "v1")
                .set(QUOTE_LABEL.CONFIDENCE, 0.8f)
                .set(QUOTE_LABEL.RATIONALE, "second")
                .set(
                        QUOTE_LABEL.CREATED_AT,
                        Instant.parse("2025-01-01T11:00:00Z").atOffset(java.time.ZoneOffset.UTC))
                .execute();

        // When
        List<PersistedQuoteAndLabelEdge> labels = labelAssessmentRepository.findByQuoteId(quoteId);

        // Then - should be ordered by created_at DESC (newest first)
        assertThat(labels).hasSize(2);
        assertThat(labels.get(0).rationale()).isEqualTo("second");
        assertThat(labels.get(1).rationale()).isEqualTo("first");
    }

    @Test
    @DisplayName("Should cascade delete when quote is deleted")
    void shouldCascadeDeleteQuote() {
        // Given
        labelAssessmentRepository.save(
                aQuoteAndLabelAssessment(quoteEntity.id(), labelEntity.id()).build());

        // When - delete quote using jOOQ
        dsl.deleteFrom(QUOTE).where(QUOTE.ID.eq(quoteEntity.id())).execute();

        // Then - quote_label should be deleted too (ON DELETE CASCADE)
        List<PersistedQuoteAndLabelEdge> labels = labelAssessmentRepository.findByQuoteId(quoteId);
        assertThat(labels).isEmpty();
    }

    @Test
    @DisplayName("Should handle confidence edge cases")
    void shouldHandleConfidenceEdgeCases() {
        // When - link with min and max confidence
        Entity<UUID, Label> labelEntity2 = labelRepository.save(aLabelContent().build());

        labelAssessmentRepository.save(aQuoteAndLabelAssessmentWithRationale(quoteEntity.id(), labelEntity.id(), "min")
                .confidence(0.0f)
                .build());
        labelAssessmentRepository.save(aQuoteAndLabelAssessmentWithRationale(quoteEntity.id(), labelEntity2.id(), "max")
                .confidence(1.0f)
                .build());

        // Then - both should be accepted (CHECK constraint 0..1)
        List<PersistedQuoteAndLabelEdge> labels = labelAssessmentRepository.findByQuoteId(quoteId);
        assertThat(labels).hasSize(2);
        assertThat(labels).extracting(PersistedQuoteAndLabelEdge::confidence).containsExactlyInAnyOrder(0.0f, 1.0f);
    }
}
