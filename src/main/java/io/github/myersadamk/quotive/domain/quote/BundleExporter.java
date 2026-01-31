package io.github.myersadamk.quotive.domain.quote;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import io.github.myersadamk.quotive.api.adapter.rest.model.ExportQuotesRequest;
import io.github.myersadamk.quotive.config.TaxonomyConfig;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.repository.LabelRepository;
import io.github.myersadamk.quotive.data.repository.QuoteRepository;
import io.github.myersadamk.quotive.domain.label.model.Label;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.zip.GZIPOutputStream;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

/**
 * Service for exporting data to mobile-compatible gzipped JSON bundles.
 *
 * <p>Produces versioned bundles containing quotes, labels, and taxonomy metadata,
 * suitable for embedding in mobile app binaries or serving via CDN.
 */
@Component
@RequiredArgsConstructor
public class BundleExporter {

    private static final DateTimeFormatter VERSION_FORMATTER =
            DateTimeFormatter.ofPattern("yyyyMMdd.HHmmss").withZone(ZoneOffset.UTC);

    private static final ObjectMapper EXPORT_MAPPER = new ObjectMapper().disable(SerializationFeature.INDENT_OUTPUT);

    private final QuoteRepository quoteRepository;
    private final LabelRepository labelRepository;
    private final TaxonomyConfig taxonomyConfig;
    private final Clock clock;

    /**
     * Export labeled quotes with their labels as a mobile-compatible bundle.
     *
     * @param limit maximum number of quotes to export
     * @param offset starting position for pagination
     * @return bundle containing labeled quotes with labels and label catalog
     */
    public QuoteBundle exportQuotes(int limit, int offset) {
        return exportQuotes(limit, offset, new ExportQuotesRequest(null, List.of(), List.of()));
    }

    /**
     * Export labeled quotes with filtering as a mobile-compatible bundle.
     *
     * @param limit maximum number of quotes to export
     * @param offset starting position for pagination
     * @param filters filtering criteria (character count, included pillars, label exclusions)
     * @return bundle containing filtered quotes with labels and label catalog
     */
    public QuoteBundle exportQuotes(int limit, int offset, ExportQuotesRequest filters) {
        var quoteEntities = quoteRepository.findLabeledQuotesWithFilters(
                limit, offset, filters.maxCharacterCount(), filters.includePillars(), filters.excludeLabels());
        var quoteIds = quoteEntities.stream().map(Entity::id).toList();

        Map<UUID, List<Entity<UUID, Label>>> labelsByQuoteId =
                quoteIds.isEmpty() ? Map.of() : labelRepository.findLabelsByQuoteIdsWithEdgeData(quoteIds);

        var includedPillars = filters.includePillarsSet();

        var bundleQuotes = quoteEntities.stream()
                .map(q -> toBundledQuote(q, labelsByQuoteId.getOrDefault(q.id(), List.of()), includedPillars))
                .toList();

        var labelCatalog = labelRepository.findAll().stream()
                .filter(e -> includedPillars.isEmpty()
                        || includedPillars.contains(e.data().category()))
                .map(this::toBundledLabel)
                .toList();

        return new QuoteBundle(generateVersion(), formatTimestamp(), bundleQuotes, labelCatalog);
    }

    /**
     * Export the full taxonomy with pillar metadata for mobile UI.
     * Includes pillar displayNames, descriptions, and all allowed values.
     *
     * @return taxonomy export with pillar metadata
     */
    public TaxonomyExport exportTaxonomy() {
        var pillars = taxonomyConfig.pillars().entrySet().stream()
                .map(e -> new BundlePillar(
                        e.getKey(),
                        e.getValue().displayName(),
                        e.getValue().description(),
                        e.getValue().values()))
                .toList();

        return new TaxonomyExport(
                generateVersion(), formatTimestamp(), taxonomyConfig.version(), taxonomyConfig.description(), pillars);
    }

    /**
     * Compress an exportable bundle to gzipped JSON.
     *
     * @param exportable the bundle to compress
     * @return gzipped bytes with suggested filename
     */
    public GzippedExport gzip(Exportable exportable) {
        try {
            byte[] json = EXPORT_MAPPER.writeValueAsBytes(exportable);

            var baos = new ByteArrayOutputStream();
            try (var gzip = new GZIPOutputStream(baos)) {
                gzip.write(json);
            }

            return new GzippedExport(baos.toByteArray(), exportable.filename());
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to gzip export", e);
        }
    }

    private BundledQuote toBundledQuote(
            Entity<UUID, Quote> entity, List<Entity<UUID, Label>> labels, Set<String> includedPillars) {
        var quote = entity.data();
        var labelKeys = labels.stream()
                .map(l -> l.data().key())
                .filter(key -> includedPillars.isEmpty() || includedPillars.contains(key.split("\\.")[0]))
                .toList();

        return new BundledQuote(
                entity.id().toString(),
                quote.text(),
                quote.authorName(),
                quote.sourceTitle(),
                quote.sourceYear(),
                labelKeys);
    }

    private BundledLabel toBundledLabel(Entity<UUID, Label> entity) {
        var label = entity.data();
        return new BundledLabel(entity.id().toString(), label.key(), label.displayName(), label.category(), null);
    }

    private String generateVersion() {
        return VERSION_FORMATTER.format(clock.instant());
    }

    private String formatTimestamp() {
        return clock.instant().atZone(ZoneOffset.UTC).format(DateTimeFormatter.ISO_INSTANT);
    }

    /**
     * Marker interface for types that can be gzipped by this exporter.
     */
    public sealed interface Exportable permits QuoteBundle, TaxonomyExport {
        String version();

        String filename();
    }

    /**
     * Result of gzip compression.
     */
    public record GzippedExport(byte[] data, String filename) {
        public GzippedExport {
            Objects.requireNonNull(data, "data must not be null");
            Objects.requireNonNull(filename, "filename must not be null");
        }

        public int size() {
            return data.length;
        }
    }

    /**
     * Complete bundle structure matching mobile app's expected format.
     */
    @Builder
    public record QuoteBundle(String version, String exportedAt, List<BundledQuote> quotes, List<BundledLabel> labels)
            implements Exportable {
        public QuoteBundle {
            Objects.requireNonNull(version, "version must not be null");
            Objects.requireNonNull(exportedAt, "exportedAt must not be null");
            Objects.requireNonNull(quotes, "quotes must not be null");
            Objects.requireNonNull(labels, "labels must not be null");
        }

        @Override
        public String filename() {
            return "quotes-" + version + ".json.gz";
        }
    }

    /**
     * Full taxonomy export including pillar metadata for mobile filtering UI.
     */
    @Builder
    public record TaxonomyExport(
            String version,
            String exportedAt,
            String taxonomyVersion,
            String taxonomyDescription,
            List<BundlePillar> pillars)
            implements Exportable {
        public TaxonomyExport {
            Objects.requireNonNull(version, "version must not be null");
            Objects.requireNonNull(exportedAt, "exportedAt must not be null");
            Objects.requireNonNull(taxonomyVersion, "taxonomyVersion must not be null");
            Objects.requireNonNull(pillars, "pillars must not be null");
        }

        @Override
        public String filename() {
            return "taxonomy-" + version + ".json.gz";
        }
    }

    /**
     * Pillar metadata for mobile UI (filtering, display).
     */
    @Builder
    public record BundlePillar(String key, String displayName, String description, List<String> values) {
        public BundlePillar {
            Objects.requireNonNull(key, "key must not be null");
            Objects.requireNonNull(displayName, "displayName must not be null");
            Objects.requireNonNull(values, "values must not be null");
        }
    }

    /**
     * Quote representation for mobile bundle.
     * Labels are denormalized to just keys - full label metadata lives in the bundle's labelCatalog.
     */
    @Builder
    public record BundledQuote(
            String id,
            String text,
            String authorName,
            @Nullable String source,
            @Nullable Integer sourceYear,
            List<String> labelKeys) {
        public BundledQuote {
            Objects.requireNonNull(id, "id must not be null");
            Objects.requireNonNull(text, "text must not be null");
            Objects.requireNonNull(authorName, "authorName must not be null");
            Objects.requireNonNull(labelKeys, "labelKeys must not be null");
        }
    }

    /**
     * Label representation for mobile bundle.
     */
    @Builder
    public record BundledLabel(String id, String key, String displayName, String category, @Nullable Float confidence) {
        public BundledLabel {
            Objects.requireNonNull(id, "id must not be null");
            Objects.requireNonNull(key, "key must not be null");
            Objects.requireNonNull(displayName, "displayName must not be null");
            Objects.requireNonNull(category, "category must not be null");
        }
    }
}
