package io.github.myersadamk.quotive.domain.label;

import static io.github.myersadamk.quotive.data.entity.QuoteTestBuilder.aQuoteByRumi;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.myersadamk.quotive.config.CacheConfig;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.PersistedQuoteAndLabelEdge;
import io.github.myersadamk.quotive.data.repository.LabelAssessmentRepository;
import io.github.myersadamk.quotive.data.repository.LabelRepository;
import io.github.myersadamk.quotive.data.repository.QuoteRepository;
import io.github.myersadamk.quotive.domain.quote.QuoteDeduplicationService;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import io.github.myersadamk.quotive.domain.quote.model.QuoteAndLabelEdge;
import io.github.myersadamk.quotive.test.DataJooqTest;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

/**
 * Integration tests for labeling persistence flow.
 *
 * <p>Tests the path: LabelRegistry -> LabelRepository -> LabelAssessmentRepository
 * ensuring that rationale and all provenance metadata is correctly persisted.
 */
@DataJooqTest
@DisplayName("Labeling Persistence Integration Tests")
@Import({
    LabelRegistry.class,
    LabelRepository.class,
    LabelAssessmentRepository.class,
    QuoteRepository.class,
    QuoteDeduplicationService.class
})
@EnableConfigurationProperties(CacheConfig.class)
@TestPropertySource(properties = "quotive-ai.cache.label-ttl-minutes=60")
class LabelingPersistenceIntegrationTest {

    @Autowired
    LabelRegistry labelRegistry;

    @Autowired
    LabelAssessmentRepository labelAssessmentRepository;

    @Autowired
    LabelRepository labelRepository;

    @Autowired
    QuoteRepository quoteRepository;

    Entity<UUID, Quote> quoteEntity;

    @BeforeEach
    void setUp() {
        quoteEntity = quoteRepository.save(aQuoteByRumi().build());
    }

    @Nested
    @DisplayName("LabelRegistry.registerLabel")
    class RegisterLabel {

        @Test
        @DisplayName("Should create label from key and return ID")
        void shouldCreateLabelFromKey() {
            // When - use unique category to avoid pre-seeded labels
            UUID labelId = labelRegistry.registerLabel("testcat.calm");

            // Then
            assertThat(labelId).isNotNull();

            var labels = labelRepository.findByCategory("testcat");
            assertThat(labels).hasSize(1);
            assertThat(labels.get(0).data().key()).isEqualTo("testcat.calm");
            assertThat(labels.get(0).data().displayName()).isEqualTo("Calm");
            assertThat(labels.get(0).data().category()).isEqualTo("testcat");
        }

        @Test
        @DisplayName("Should return same ID for duplicate registration (cached)")
        void shouldReturnSameIdForDuplicateRegistration() {
            // Given - use unique category
            UUID firstId = labelRegistry.registerLabel("testcat2.serene");

            // When
            UUID secondId = labelRegistry.registerLabel("testcat2.serene");

            // Then
            assertThat(secondId).isEqualTo(firstId);

            // Verify only one label exists
            var labels = labelRepository.findByCategory("testcat2");
            assertThat(labels).hasSize(1);
        }
    }

    @Nested
    @DisplayName("LabelRegistry.persistEdge")
    class PersistEdge {

        @Test
        @DisplayName("Should persist edge with rationale")
        void shouldPersistEdgeWithRationale() {
            // Given
            UUID labelId = labelRegistry.registerLabel("mood.calm");
            String rationale = "The quote expresses a calm and peaceful sentiment";

            var edge = QuoteAndLabelEdge.builder()
                    .quoteId(quoteEntity.id())
                    .labelId(labelId)
                    .modelName("llama3.2")
                    .modelVersion("1.1")
                    .confidence(null)
                    .rationale(rationale)
                    .build();

            // When
            labelRegistry.persistEdge(List.of(edge));

            // Then
            List<PersistedQuoteAndLabelEdge> persisted = labelAssessmentRepository.findByQuoteId(quoteEntity.id());

            assertThat(persisted).hasSize(1);
            assertThat(persisted.get(0).quoteId()).isEqualTo(quoteEntity.id());
            assertThat(persisted.get(0).labelId()).isEqualTo(labelId);
            assertThat(persisted.get(0).modelName()).isEqualTo("llama3.2");
            assertThat(persisted.get(0).modelVersion()).isEqualTo("1.1");
            assertThat(persisted.get(0).rationale()).isEqualTo(rationale);
            assertThat(persisted.get(0).createdAt()).isNotNull();
        }

        @Test
        @DisplayName("Should persist edge with null rationale")
        void shouldPersistEdgeWithNullRationale() {
            // Given
            UUID labelId = labelRegistry.registerLabel("mood.energetic");

            var edge = QuoteAndLabelEdge.builder()
                    .quoteId(quoteEntity.id())
                    .labelId(labelId)
                    .modelName("llama3.2")
                    .modelVersion("1.0")
                    .confidence(null)
                    .rationale(null)
                    .build();

            // When
            labelRegistry.persistEdge(List.of(edge));

            // Then
            List<PersistedQuoteAndLabelEdge> persisted = labelAssessmentRepository.findByQuoteId(quoteEntity.id());

            assertThat(persisted).hasSize(1);
            assertThat(persisted.get(0).rationale()).isNull();
        }

        @Test
        @DisplayName("Should persist multiple edges in one call")
        void shouldPersistMultipleEdges() {
            // Given
            UUID moodLabelId = labelRegistry.registerLabel("mood.calm");
            UUID topicLabelId = labelRegistry.registerLabel("topic.spirituality");

            var edge1 = QuoteAndLabelEdge.builder()
                    .quoteId(quoteEntity.id())
                    .labelId(moodLabelId)
                    .modelName("llama3.2")
                    .modelVersion("1.1")
                    .rationale("Mood rationale")
                    .build();

            var edge2 = QuoteAndLabelEdge.builder()
                    .quoteId(quoteEntity.id())
                    .labelId(topicLabelId)
                    .modelName("llama3.2")
                    .modelVersion("1.1")
                    .rationale("Topic rationale")
                    .build();

            // When
            labelRegistry.persistEdge(List.of(edge1, edge2));

            // Then
            List<PersistedQuoteAndLabelEdge> persisted = labelAssessmentRepository.findByQuoteId(quoteEntity.id());

            assertThat(persisted).hasSize(2);
            assertThat(persisted)
                    .extracting(PersistedQuoteAndLabelEdge::rationale)
                    .containsExactlyInAnyOrder("Mood rationale", "Topic rationale");
        }

        @Test
        @DisplayName("Should handle long rationale text")
        void shouldHandleLongRationaleText() {
            // Given
            UUID labelId = labelRegistry.registerLabel("tone.profound");
            String longRationale = "I would classify the tone of this quote as \"profound\". "
                    + "The language and phrasing used by the author conveys a sense of depth, "
                    + "wisdom, and insight that is typical of profound statements. "
                    + "The quote speaks to universal truths about the human experience "
                    + "and invites reflection on deeper meanings of life and existence. "
                    + "The metaphorical language and philosophical undertones further "
                    + "emphasize the profound nature of the message being conveyed.";

            var edge = QuoteAndLabelEdge.builder()
                    .quoteId(quoteEntity.id())
                    .labelId(labelId)
                    .modelName("llama3.2")
                    .modelVersion("1.1")
                    .rationale(longRationale)
                    .build();

            // When
            labelRegistry.persistEdge(List.of(edge));

            // Then
            List<PersistedQuoteAndLabelEdge> persisted = labelAssessmentRepository.findByQuoteId(quoteEntity.id());

            assertThat(persisted).hasSize(1);
            assertThat(persisted.get(0).rationale()).isEqualTo(longRationale);
        }
    }

    @Nested
    @DisplayName("End-to-end flow")
    class EndToEndFlow {

        @Test
        @DisplayName("Should simulate full labeling result persistence")
        void shouldSimulateFullLabelingFlow() {
            // Given - simulate what QuoteLabelingService.persistLabel does
            // Use unique category to avoid pre-seeded labels
            String pillar = "testpillar";
            String value = "tranquil";
            String rationale = "The quote evokes feelings of peace and tranquility";

            // Build label key (format: pillar.value)
            String labelKey = pillar + "." + value;

            // Register label (this is what LabelRegistry.registerLabel does)
            UUID labelId = labelRegistry.registerLabel(labelKey);

            // Create edge (this is what QuoteLabelingService.persistLabel builds)
            var edge = QuoteAndLabelEdge.builder()
                    .quoteId(quoteEntity.id())
                    .labelId(labelId)
                    .modelName("llama3.2")
                    .modelVersion("1.1")
                    .confidence(null)
                    .rationale(rationale)
                    .build();

            // When - persist the edge
            labelRegistry.persistEdge(List.of(edge));

            // Then - verify full persistence
            List<PersistedQuoteAndLabelEdge> persisted = labelAssessmentRepository.findByQuoteId(quoteEntity.id());

            assertThat(persisted).hasSize(1);

            PersistedQuoteAndLabelEdge result = persisted.get(0);
            assertThat(result.quoteId()).isEqualTo(quoteEntity.id());
            assertThat(result.modelName()).isEqualTo("llama3.2");
            assertThat(result.modelVersion()).isEqualTo("1.1");
            assertThat(result.rationale()).isEqualTo(rationale);

            // Verify label was created correctly by looking it up by ID
            var label = labelRepository.findById(labelId);
            assertThat(label).isPresent();
            assertThat(label.get().data().key()).isEqualTo("testpillar.tranquil");
            assertThat(label.get().data().displayName()).isEqualTo("Tranquil");
        }
    }
}
