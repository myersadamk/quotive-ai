package io.github.myersadamk.quotive.api.adapter.graphql.dataloader;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import io.github.myersadamk.quotive.api.adapter.graphql.model.LabelModel;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.domain.label.model.Label;
import io.github.myersadamk.quotive.domain.quote.QuoteLabelProjectionService;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.dataloader.BatchLoaderEnvironment;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;

@ExtendWith(MockitoExtension.class)
@DisplayName("QuoteLabelsWithEdgeDataBatchLoader unit tests")
class QuoteLabelsWithEdgeDataBatchLoaderTest {

    @Mock
    QuoteLabelProjectionService projectionService;

    @Mock
    BatchLoaderEnvironment env;

    @Test
    @DisplayName("should wrap labels and pad missing quote ids with empty list")
    void shouldWrapLabelsAndPadMissing() {
        var quote1 = UUID.randomUUID();
        var quote2 = UUID.randomUUID();
        Label label = Label.builder()
                .key("topic.wisdom")
                .displayName("Wisdom")
                .category("topic")
                .confidence(0.92f)
                .rationale("Reasoning")
                .build();
        Entity<UUID, Label> labelEntity =
                new Entity<>(UUID.randomUUID(), label, EntityMetadata.builder().build());
        var labelModel = LabelModel.fromEntity(labelEntity);

        when(projectionService.findLabelsByQuoteIds(Set.of(quote1, quote2)))
                .thenReturn(Map.of(quote1, List.of(labelModel)));

        var loader = new QuoteLabelsWithEdgeDataBatchLoader(projectionService);
        @SuppressWarnings("unchecked")
        Map<UUID, QuoteLabelsWithEdgeDataBatchLoader.LoadedLabels> result =
                Mono.from(loader.load(Set.of(quote1, quote2), env)).block();

        assertThat(result).containsKeys(quote1, quote2);
        assertThat(result.get(quote1).values()).hasSize(1);
        assertThat(result.get(quote2).values()).isEmpty();
    }
}
