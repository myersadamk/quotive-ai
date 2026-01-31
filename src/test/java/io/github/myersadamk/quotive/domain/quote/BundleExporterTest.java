package io.github.myersadamk.quotive.domain.quote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.myersadamk.quotive.api.adapter.rest.model.ExportQuotesRequest;
import io.github.myersadamk.quotive.api.adapter.rest.model.ExportQuotesRequest.LabelExclusion;
import io.github.myersadamk.quotive.config.TaxonomyConfig;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.data.repository.LabelRepository;
import io.github.myersadamk.quotive.data.repository.QuoteRepository;
import io.github.myersadamk.quotive.domain.label.model.Label;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import java.io.ByteArrayInputStream;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.zip.GZIPInputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

class BundleExporterTest {

    @Nested
    class BundledQuoteRecord {

        @Test
        void shouldHaveRequiredFields() {
            var quote = new BundleExporter.BundledQuote(
                    "550e8400-e29b-41d4-a716-446655440000",
                    "Test quote text",
                    "Test Author",
                    null,
                    null,
                    List.of("mood.calm", "topic.love"));

            assertThat(quote.id()).isEqualTo("550e8400-e29b-41d4-a716-446655440000");
            assertThat(quote.text()).isEqualTo("Test quote text");
            assertThat(quote.authorName()).isEqualTo("Test Author");
            assertThat(quote.labelKeys()).containsExactly("mood.calm", "topic.love");
        }
    }

    @Nested
    class BundledLabelRecord {

        @Test
        void shouldHaveRequiredFields() {
            var label = new BundleExporter.BundledLabel(
                    "550e8400-e29b-41d4-a716-446655440001", "mood.calm", "Calm", "mood", 0.85f);

            assertThat(label.id()).isEqualTo("550e8400-e29b-41d4-a716-446655440001");
            assertThat(label.key()).isEqualTo("mood.calm");
            assertThat(label.displayName()).isEqualTo("Calm");
            assertThat(label.category()).isEqualTo("mood");
            assertThat(label.confidence()).isEqualTo(0.85f);
        }
    }

    @Nested
    class QuoteBundleRecord {

        @Test
        void shouldHaveVersionAndTimestamp() {
            var bundle = new BundleExporter.QuoteBundle("20260121.1", "2026-01-21T12:00:00Z", List.of(), List.of());

            assertThat(bundle.version()).isEqualTo("20260121.1");
            assertThat(bundle.exportedAt()).isEqualTo("2026-01-21T12:00:00Z");
            assertThat(bundle.quotes()).isEmpty();
            assertThat(bundle.labels()).isEmpty();
        }

        @Test
        void shouldGenerateFilename() {
            var bundle =
                    new BundleExporter.QuoteBundle("20260121.120000", "2026-01-21T12:00:00Z", List.of(), List.of());

            assertThat(bundle.filename()).isEqualTo("quotes-20260121.120000.json.gz");
        }
    }

    @Nested
    @ExtendWith(MockitoExtension.class)
    class ExportQuotes {

        @Mock
        QuoteRepository quoteRepository;

        @Mock
        LabelRepository labelRepository;

        @Mock
        TaxonomyConfig taxonomyConfig;

        Clock fixedClock = Clock.fixed(Instant.parse("2026-01-21T12:00:00Z"), ZoneOffset.UTC);

        BundleExporter exporter;

        @BeforeEach
        void setUp() {
            exporter = new BundleExporter(quoteRepository, labelRepository, taxonomyConfig, fixedClock);
        }

        @Test
        void shouldExportLabeledQuotesWithLabels() {
            // Given
            var quoteId = UUID.fromString("550e8400-e29b-41d4-a716-446655440000");
            var labelId = UUID.fromString("550e8400-e29b-41d4-a716-446655440001");
            var metadata = new EntityMetadata(Instant.now(), Instant.now(), true);

            var quote =
                    Quote.builder().text("Test quote").authorName("Test Author").build();
            var quoteEntity = new Entity<>(quoteId, quote, metadata);

            var label = Label.builder()
                    .key("mood.calm")
                    .displayName("Calm")
                    .category("mood")
                    .confidence(0.85f)
                    .build();
            var labelEntity = new Entity<>(labelId, label, metadata);

            when(quoteRepository.findLabeledQuotesWithFilters(eq(50000), eq(0), isNull(), anyList(), anyList()))
                    .thenReturn(List.of(quoteEntity));
            when(labelRepository.findLabelsByQuoteIdsWithEdgeData(List.of(quoteId)))
                    .thenReturn(Map.of(quoteId, List.of(labelEntity)));
            when(labelRepository.findAll()).thenReturn(List.of(labelEntity));

            // When
            var bundle = exporter.exportQuotes(50000, 0);

            // Then
            assertThat(bundle.version()).startsWith("20260121.");
            assertThat(bundle.exportedAt()).isEqualTo("2026-01-21T12:00:00Z");
            assertThat(bundle.quotes()).hasSize(1);
            assertThat(bundle.quotes().get(0).text()).isEqualTo("Test quote");
            assertThat(bundle.quotes().get(0).labelKeys()).containsExactly("mood.calm");
            assertThat(bundle.labels()).hasSize(1);
        }

        @Test
        void shouldHandleQuotesWithNoLabels() {
            // Given
            var quoteId = UUID.fromString("550e8400-e29b-41d4-a716-446655440000");
            var metadata = new EntityMetadata(Instant.now(), Instant.now(), true);

            var quote = Quote.builder()
                    .text("Labeled quote without specific labels")
                    .authorName("Author")
                    .build();
            var quoteEntity = new Entity<>(quoteId, quote, metadata);

            when(quoteRepository.findLabeledQuotesWithFilters(eq(50000), eq(0), isNull(), anyList(), anyList()))
                    .thenReturn(List.of(quoteEntity));
            when(labelRepository.findLabelsByQuoteIdsWithEdgeData(anyList())).thenReturn(Map.of());
            when(labelRepository.findAll()).thenReturn(List.of());

            // When
            var bundle = exporter.exportQuotes(50000, 0);

            // Then
            assertThat(bundle.quotes()).hasSize(1);
            assertThat(bundle.quotes().get(0).labelKeys()).isEmpty();
        }

        @Test
        void shouldPassFiltersToRepository() {
            // Given
            var filters = new ExportQuotesRequest(
                    280, List.of("mood", "tone"), List.of(new LabelExclusion("domain", List.of("literature"))));

            when(quoteRepository.findLabeledQuotesWithFilters(anyInt(), anyInt(), any(), anyList(), anyList()))
                    .thenReturn(List.of());
            when(labelRepository.findAll()).thenReturn(List.of());

            // When
            exporter.exportQuotes(100, 0, filters);

            // Then
            verify(quoteRepository)
                    .findLabeledQuotesWithFilters(
                            eq(100), eq(0), eq(280), eq(filters.includePillars()), eq(filters.excludeLabels()));
        }

        @Test
        void shouldFilterLabelKeysToIncludedPillars() {
            // Given
            var quoteId = UUID.fromString("550e8400-e29b-41d4-a716-446655440000");
            var moodLabelId = UUID.fromString("550e8400-e29b-41d4-a716-446655440001");
            var topicLabelId = UUID.fromString("550e8400-e29b-41d4-a716-446655440002");
            var metadata = new EntityMetadata(Instant.now(), Instant.now(), true);

            var quote = Quote.builder().text("Test").authorName("Author").build();
            var quoteEntity = new Entity<>(quoteId, quote, metadata);

            var moodLabel = Label.builder()
                    .key("mood.calm")
                    .displayName("Calm")
                    .category("mood")
                    .build();
            var topicLabel = Label.builder()
                    .key("topic.courage")
                    .displayName("Courage")
                    .category("topic")
                    .build();
            var moodLabelEntity = new Entity<>(moodLabelId, moodLabel, metadata);
            var topicLabelEntity = new Entity<>(topicLabelId, topicLabel, metadata);

            var filters = new ExportQuotesRequest(null, List.of("mood"), List.of());

            when(quoteRepository.findLabeledQuotesWithFilters(anyInt(), anyInt(), any(), anyList(), anyList()))
                    .thenReturn(List.of(quoteEntity));
            when(labelRepository.findLabelsByQuoteIdsWithEdgeData(anyList()))
                    .thenReturn(Map.of(quoteId, List.of(moodLabelEntity, topicLabelEntity)));
            when(labelRepository.findAll()).thenReturn(List.of(moodLabelEntity, topicLabelEntity));

            // When
            var bundle = exporter.exportQuotes(100, 0, filters);

            // Then - only mood labels in output
            assertThat(bundle.quotes().get(0).labelKeys()).containsExactly("mood.calm");
            assertThat(bundle.labels()).hasSize(1);
            assertThat(bundle.labels().get(0).category()).isEqualTo("mood");
        }
    }

    @Nested
    @ExtendWith(MockitoExtension.class)
    class GzipExport {

        @Mock
        QuoteRepository quoteRepository;

        @Mock
        LabelRepository labelRepository;

        @Mock
        TaxonomyConfig taxonomyConfig;

        Clock fixedClock = Clock.fixed(Instant.parse("2026-01-21T12:00:00Z"), ZoneOffset.UTC);

        BundleExporter exporter;

        @BeforeEach
        void setUp() {
            exporter = new BundleExporter(quoteRepository, labelRepository, taxonomyConfig, fixedClock);
        }

        @Test
        void shouldCompressQuoteBundleToGzip() throws Exception {
            // Given
            var bundle = new BundleExporter.QuoteBundle(
                    "20260121.120000",
                    "2026-01-21T12:00:00Z",
                    List.of(new BundleExporter.BundledQuote(
                            "id1", "Test quote", "Test Author", null, null, List.of("mood.calm"))),
                    List.of());

            // When
            var gzipped = exporter.gzip(bundle);

            // Then
            assertThat(gzipped.filename()).isEqualTo("quotes-20260121.120000.json.gz");
            assertThat(gzipped.data()).isNotEmpty();

            // Verify it's valid gzip
            var gis = new GZIPInputStream(new ByteArrayInputStream(gzipped.data()));
            var decompressed = new String(gis.readAllBytes());
            assertThat(decompressed).contains("Test quote");
            assertThat(decompressed).contains("Test Author");
        }

        @Test
        void shouldReportCompressedSize() {
            // Given
            var bundle =
                    new BundleExporter.QuoteBundle("20260121.120000", "2026-01-21T12:00:00Z", List.of(), List.of());

            // When
            var gzipped = exporter.gzip(bundle);

            // Then
            assertThat(gzipped.size()).isEqualTo(gzipped.data().length);
            assertThat(gzipped.size()).isGreaterThan(0);
        }
    }
}
