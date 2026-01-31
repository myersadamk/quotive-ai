package io.github.myersadamk.quotive.api.adapter.rest;

import static io.github.myersadamk.quotive.data.entity.LabelTestBuilder.aDomainLabel;
import static io.github.myersadamk.quotive.data.entity.LabelTestBuilder.aMoodLabel;
import static io.github.myersadamk.quotive.data.entity.LabelTestBuilder.aTopicLabel;
import static io.github.myersadamk.quotive.data.entity.QuoteAndLabelEdgeTestBuilder.aQuoteAndLabelAssessment;
import static io.github.myersadamk.quotive.data.entity.QuoteTestBuilder.aQuote;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.repository.LabelAssessmentRepository;
import io.github.myersadamk.quotive.data.repository.LabelRepository;
import io.github.myersadamk.quotive.data.repository.QuoteRepository;
import io.github.myersadamk.quotive.domain.label.model.Label;
import io.github.myersadamk.quotive.domain.quote.BundleExporter;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import io.github.myersadamk.quotive.test.RestIntegrationTest;
import java.io.ByteArrayInputStream;
import java.util.UUID;
import java.util.zip.GZIPInputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@RestIntegrationTest
@DisplayName("POST /api/admin/export/quotes")
class ExportQuotesIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    QuoteRepository quoteRepository;

    @Autowired
    LabelRepository labelRepository;

    @Autowired
    LabelAssessmentRepository labelAssessmentRepository;

    @Autowired
    ObjectMapper objectMapper;

    @Nested
    @DisplayName("Basic export")
    class BasicExport {

        @Test
        @DisplayName("should export quotes as gzipped JSON")
        void shouldExportQuotesAsGzippedJson() throws Exception {
            // Given: a labeled quote
            var quote =
                    quoteRepository.save(aQuote().text("Integration test quote").build());
            var label = labelRepository.save(aMoodLabel("calm").build());
            labelAssessmentRepository.save(
                    aQuoteAndLabelAssessment(quote.id(), label.id()).build());

            // When: export endpoint is called with empty body (no filters)
            var result = mockMvc.perform(post("/api/admin/export/quotes")
                            .header("X-Test-User", "admin-user")
                            .header("X-Test-Role", "admin")
                            .param("limit", "100")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Type", "application/gzip"))
                    .andReturn();

            // Then: response is valid gzipped JSON bundle structure
            byte[] compressed = result.getResponse().getContentAsByteArray();
            assertThat(compressed).isNotEmpty();

            var bundle = decompress(compressed);
            assertThat(bundle.version()).matches("\\d{8}\\.\\d{6}");
            assertThat(bundle.exportedAt()).isNotBlank();
            assertThat(bundle.quotes()).hasSize(1);
            assertThat(bundle.quotes().get(0).text()).isEqualTo("Integration test quote");
        }

        @Test
        @DisplayName("should accept request without body")
        void shouldAcceptRequestWithoutBody() throws Exception {
            // When: POST without body
            var result = mockMvc.perform(post("/api/admin/export/quotes")
                            .header("X-Test-User", "admin-user")
                            .header("X-Test-Role", "admin")
                            .param("limit", "10"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Type", "application/gzip"))
                    .andReturn();

            // Then: valid response
            var bundle = decompress(result.getResponse().getContentAsByteArray());
            assertThat(bundle.quotes()).isNotNull();
        }
    }

    @Nested
    @DisplayName("Filtering")
    class Filtering {

        Entity<UUID, Quote> shortQuote;
        Entity<UUID, Quote> longQuote;
        Entity<UUID, Quote> quoteMoodAndTopic;
        Entity<UUID, Quote> quoteDomainOnly;
        Entity<UUID, Label> moodLabel;
        Entity<UUID, Label> topicLabel;
        Entity<UUID, Label> domainLitLabel;

        @BeforeEach
        void setUpTestData() {
            // Create quotes
            shortQuote = quoteRepository.save(
                    aQuote().text("Short").authorName("Author").build());
            longQuote = quoteRepository.save(
                    aQuote().text("This is a much longer quote that exceeds fifty characters easily")
                            .authorName("Author")
                            .build());
            quoteMoodAndTopic = quoteRepository.save(
                    aQuote().text("Mood and topic").authorName("Author").build());
            quoteDomainOnly = quoteRepository.save(
                    aQuote().text("Domain only").authorName("Author").build());

            // Create labels
            moodLabel = labelRepository.save(aMoodLabel("calm").build());
            topicLabel = labelRepository.save(aTopicLabel("courage").build());
            domainLitLabel = labelRepository.save(aDomainLabel("literature").build());

            // Link: shortQuote has mood
            labelAssessmentRepository.save(
                    aQuoteAndLabelAssessment(shortQuote.id(), moodLabel.id()).build());
            // Link: longQuote has mood
            labelAssessmentRepository.save(
                    aQuoteAndLabelAssessment(longQuote.id(), moodLabel.id()).build());
            // Link: quoteMoodAndTopic has both mood and topic
            labelAssessmentRepository.save(aQuoteAndLabelAssessment(quoteMoodAndTopic.id(), moodLabel.id())
                    .build());
            labelAssessmentRepository.save(aQuoteAndLabelAssessment(quoteMoodAndTopic.id(), topicLabel.id())
                    .build());
            // Link: quoteDomainOnly has domain.literature
            labelAssessmentRepository.save(aQuoteAndLabelAssessment(quoteDomainOnly.id(), domainLitLabel.id())
                    .build());
        }

        @Test
        @DisplayName("should filter by maxCharacterCount")
        void shouldFilterByMaxCharacterCount() throws Exception {
            // When: filter to quotes <= 20 chars
            var result = mockMvc.perform(post("/api/admin/export/quotes")
                            .header("X-Test-User", "admin-user")
                            .header("X-Test-Role", "admin")
                            .param("limit", "100")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                        {"maxCharacterCount": 20}
                        """))
                    .andExpect(status().isOk())
                    .andReturn();

            // Then: long quote excluded
            var bundle = decompress(result.getResponse().getContentAsByteArray());
            assertThat(bundle.quotes()).hasSize(3);
            assertThat(bundle.quotes())
                    .extracting(BundleExporter.BundledQuote::id)
                    .doesNotContain(longQuote.id().toString());
        }

        @Test
        @DisplayName("should filter by includePillars")
        void shouldFilterByIncludePillars() throws Exception {
            // When: require both mood AND topic
            var result = mockMvc.perform(
                            post("/api/admin/export/quotes")
                                    .header("X-Test-User", "admin-user")
                                    .header("X-Test-Role", "admin")
                                    .param("limit", "100")
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(
                                            """
                        {"includePillars": ["mood", "topic"]}
                        """))
                    .andExpect(status().isOk())
                    .andReturn();

            // Then: only quote with both pillars returned
            var bundle = decompress(result.getResponse().getContentAsByteArray());
            assertThat(bundle.quotes()).hasSize(1);
            assertThat(bundle.quotes().get(0).id())
                    .isEqualTo(quoteMoodAndTopic.id().toString());
            // And: output labels filtered to only mood and topic
            assertThat(bundle.labels())
                    .allMatch(l -> l.category().equals("mood") || l.category().equals("topic"));
        }

        @Test
        @DisplayName("should exclude quotes with specific labels")
        void shouldExcludeQuotesWithSpecificLabels() throws Exception {
            // When: exclude domain.literature
            var result = mockMvc.perform(
                            post("/api/admin/export/quotes")
                                    .header("X-Test-User", "admin-user")
                                    .header("X-Test-Role", "admin")
                                    .param("limit", "100")
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(
                                            """
                        {
                          "excludeLabels": [
                            {"pillar": "domain", "labels": ["literature"]}
                          ]
                        }
                        """))
                    .andExpect(status().isOk())
                    .andReturn();

            // Then: quoteDomainOnly excluded
            var bundle = decompress(result.getResponse().getContentAsByteArray());
            assertThat(bundle.quotes())
                    .extracting(BundleExporter.BundledQuote::id)
                    .doesNotContain(quoteDomainOnly.id().toString());
        }

        @Test
        @DisplayName("should apply combined filters")
        void shouldApplyCombinedFilters() throws Exception {
            // When: max 20 chars, require mood, exclude domain.literature
            var result = mockMvc.perform(
                            post("/api/admin/export/quotes")
                                    .header("X-Test-User", "admin-user")
                                    .header("X-Test-Role", "admin")
                                    .param("limit", "100")
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(
                                            """
                        {
                          "maxCharacterCount": 20,
                          "includePillars": ["mood"],
                          "excludeLabels": [
                            {"pillar": "domain", "labels": ["literature"]}
                          ]
                        }
                        """))
                    .andExpect(status().isOk())
                    .andReturn();

            // Then: short + has mood + not domain.literature
            var bundle = decompress(result.getResponse().getContentAsByteArray());
            assertThat(bundle.quotes()).hasSize(2);
            assertThat(bundle.quotes())
                    .extracting(BundleExporter.BundledQuote::id)
                    .containsExactlyInAnyOrder(
                            shortQuote.id().toString(), quoteMoodAndTopic.id().toString());
        }
    }

    @Nested
    @DisplayName("Validation")
    class Validation {

        @Test
        @DisplayName("should return 400 for empty labels in exclusion")
        void shouldRejectEmptyLabelsInExclusion() throws Exception {
            // When: excludeLabels has empty labels array
            mockMvc.perform(
                            post("/api/admin/export/quotes")
                                    .header("X-Test-User", "admin-user")
                                    .header("X-Test-Role", "admin")
                                    .param("limit", "100")
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(
                                            """
                        {
                          "excludeLabels": [
                            {"pillar": "domain", "labels": []}
                          ]
                        }
                        """))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("should return 400 for blank pillar in exclusion")
        void shouldRejectBlankPillarInExclusion() throws Exception {
            // When: excludeLabels has blank pillar
            mockMvc.perform(
                            post("/api/admin/export/quotes")
                                    .header("X-Test-User", "admin-user")
                                    .header("X-Test-Role", "admin")
                                    .param("limit", "100")
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(
                                            """
                        {
                          "excludeLabels": [
                            {"pillar": "", "labels": ["literature"]}
                          ]
                        }
                        """))
                    .andExpect(status().isBadRequest());
        }
    }

    BundleExporter.QuoteBundle decompress(byte[] compressed) throws Exception {
        var gis = new GZIPInputStream(new ByteArrayInputStream(compressed));
        return objectMapper.readValue(gis, BundleExporter.QuoteBundle.class);
    }
}
