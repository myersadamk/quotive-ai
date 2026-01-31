package io.github.myersadamk.quotive.api.adapter.graphql.dataloader;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import io.github.myersadamk.quotive.api.adapter.graphql.model.LabelModel;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.domain.label.LabelQueryService;
import io.github.myersadamk.quotive.domain.label.model.Label;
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
@DisplayName("LabelBatchLoader unit tests")
class LabelBatchLoaderTest {

    @Mock
    LabelQueryService labelQueryService;

    @Mock
    BatchLoaderEnvironment env;

    @Test
    @DisplayName("should map found labels and pad missing ids with null")
    void shouldMapFoundLabelsAndPadMissing() {
        var id1 = UUID.randomUUID();
        var id2 = UUID.randomUUID();
        Entity<UUID, Label> entity = new Entity<>(
                id1,
                Label.builder()
                        .key("mood.calm")
                        .displayName("Calm")
                        .category("mood")
                        .build(),
                EntityMetadata.builder().build());

        var loader = new LabelBatchLoader(labelQueryService);
        when(labelQueryService.findByIds(org.mockito.ArgumentMatchers.anyList()))
                .thenReturn(List.of(entity));
        Map<UUID, LabelModel> result =
                Mono.from(loader.load(Set.of(id1, id2), env)).block();

        assertThat(result).containsKeys(id1, id2);
        assertThat(result.get(id1)).isNotNull();
        assertThat(result.get(id2)).isNull();
    }
}
