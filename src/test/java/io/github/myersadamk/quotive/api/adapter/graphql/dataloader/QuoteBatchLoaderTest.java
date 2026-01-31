package io.github.myersadamk.quotive.api.adapter.graphql.dataloader;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import io.github.myersadamk.quotive.api.adapter.graphql.model.QuoteModel;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.domain.quote.QuoteQueryService;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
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
@DisplayName("QuoteBatchLoader unit tests")
class QuoteBatchLoaderTest {

    @Mock
    QuoteQueryService quoteQueryService;

    @Mock
    BatchLoaderEnvironment env;

    @Test
    @DisplayName("should map found quotes and pad missing ids with null")
    void shouldMapFoundQuotesAndPadMissing() {
        var id1 = UUID.randomUUID();
        var id2 = UUID.randomUUID();
        Entity<UUID, Quote> quoteEntity = new Entity<>(
                id1,
                Quote.builder().text("Test").authorName("Auth").build(),
                EntityMetadata.builder().build());

        var loader = new QuoteBatchLoader(quoteQueryService);
        // Capture list argument irrespective of order
        when(quoteQueryService.findByIds(org.mockito.ArgumentMatchers.anyList()))
                .thenReturn(List.of(quoteEntity));
        Map<UUID, QuoteModel> result =
                Mono.from(loader.load(Set.of(id1, id2), env)).block();
        assertThat(result).containsKeys(id1, id2);
        assertThat(result.get(id1)).isNotNull();
        assertThat(result.get(id2)).isNull();
    }
}
