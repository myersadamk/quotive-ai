package io.github.myersadamk.quotive.domain.label.filter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.myersadamk.quotive.config.TaxonomyConfig;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.domain.label.filter.LabelResponseFilter.FilterResult;
import io.github.myersadamk.quotive.domain.label.model.Label;
import io.github.myersadamk.quotive.domain.label.taxonomy.DatabaseTaxonomyProvider;
import io.github.myersadamk.quotive.domain.label.taxonomy.LabelEmbeddingService;
import io.github.myersadamk.quotive.domain.label.taxonomy.RuntimeTaxonomy;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
@DisplayName("NewValueAcceptanceFilter")
class NewValueAcceptanceFilterTest {

    @Mock
    DatabaseTaxonomyProvider dbProvider;

    @Mock
    LabelEmbeddingService labelEmbeddingService;

    @Mock
    RuntimeTaxonomy runtimeTaxonomy;

    @Mock
    TaxonomyConfig.PillarConfig pillarConfig;

    NewValueAcceptanceFilter filter;

    @BeforeEach
    void setUp() {
        filter = new NewValueAcceptanceFilter(dbProvider, labelEmbeddingService);
    }

    @Nested
    @DisplayName("When pillar is growable")
    class WhenPillarIsGrowable {

        FilterContext ctx;
        UUID labelId;

        @BeforeEach
        void setUp() {
            labelId = UUID.randomUUID();
            when(pillarConfig.isGrowable()).thenReturn(true);
            when(pillarConfig.displayName()).thenReturn("Mood");
            ctx = new FilterContext(UUID.randomUUID(), "mood", pillarConfig, runtimeTaxonomy);

            // Mock dbProvider to return an entity with the label id
            var label = new Label("tranquil", "Mood", "mood", null, null);
            when(dbProvider.addValue("mood", "tranquil", "Mood")).thenReturn(new Entity<>(labelId, label, null));
        }

        @Test
        @DisplayName("Should accept, persist, and generate embedding for new value")
        void shouldAcceptAndPersistNewValue() {
            FilterResult result = filter.filter("tranquil", ctx);

            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            assertThat(((FilterResult.Accept) result).value()).isEqualTo("tranquil");
            verify(dbProvider).addValue("mood", "tranquil", "Mood");
            verify(labelEmbeddingService).ensureEmbedding(labelId, "tranquil");
        }

        @Test
        @DisplayName("Should still accept value when embedding generation fails")
        void shouldAcceptEvenWhenEmbeddingFails() {
            // Given - embedding service throws
            doThrow(new RuntimeException("Embedding service unavailable"))
                    .when(labelEmbeddingService)
                    .ensureEmbedding(labelId, "tranquil");

            // When
            FilterResult result = filter.filter("tranquil", ctx);

            // Then - still accepts (embedding can be backfilled later)
            assertThat(result).isInstanceOf(FilterResult.Accept.class);
            assertThat(((FilterResult.Accept) result).value()).isEqualTo("tranquil");
        }
    }

    @Nested
    @DisplayName("When pillar is not growable")
    class WhenPillarIsNotGrowable {

        FilterContext ctx;

        @BeforeEach
        void setUp() {
            when(pillarConfig.isGrowable()).thenReturn(false);
            ctx = new FilterContext(UUID.randomUUID(), "era", pillarConfig, runtimeTaxonomy);
        }

        @Test
        @DisplayName("Should reject without persisting or generating embedding")
        void shouldRejectAndNotPersist() {
            FilterResult result = filter.filter("newvalue", ctx);

            assertThat(result).isInstanceOf(FilterResult.Reject.class);
            assertThat(((FilterResult.Reject) result).reason()).contains("not growable");
            verifyNoInteractions(dbProvider);
            verifyNoInteractions(labelEmbeddingService);
        }
    }
}
