package io.github.myersadamk.quotive.domain.embed;

import static net.logstash.logback.argument.StructuredArguments.keyValue;

import io.github.myersadamk.quotive.config.EmbeddingConfig;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.domain.embed.model.EmbeddedQuote;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.stereotype.Service;

/**
 * Service for generating quote embeddings via Ollama.
 * TODO: Generalize embeddings so the QuoteEmbedder is focused purely on quote operations; QuoteEmbedder can live in the Quote package
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class QuoteEmbedder {

    private final EmbeddingModel embeddingModel;
    private final EmbeddingConfig config;
    private final Clock clock;

    public List<EmbeddedQuote> embed(List<Entity<UUID, Quote>> quotes) {
        if (quotes.isEmpty()) {
            return List.of();
        }

        var texts = quotes.stream().map(q -> q.data().text()).toList();
        var request = new EmbeddingRequest(texts, null);

        log.debug("Generating embeddings", keyValue("quoteCount", quotes.size()));

        List<Embedding> embeddings;
        try {
            embeddings = embeddingModel.call(request).getResults();
        } catch (Exception e) {
            log.error("Embedding generation failed", keyValue("quoteCount", quotes.size()), e);
            throw new EmbeddingException("Failed to generate embeddings", e);
        }

        return IntStream.range(0, quotes.size())
                .mapToObj(i -> EmbeddedQuote.builder()
                        .entityId(quotes.get(i).id())
                        .sourceName(config.modelName())
                        .sourceVersion(config.modelVersion())
                        .dimension(config.dimensions())
                        .embedding(toFloatList(embeddings.get(i).getOutput()))
                        .timestamp(Instant.now(clock))
                        .build())
                .toList();
    }

    private List<Float> toFloatList(float[] array) {
        var result = new ArrayList<Float>(array.length);
        for (float f : array) {
            result.add(f);
        }
        return result;
    }
}
