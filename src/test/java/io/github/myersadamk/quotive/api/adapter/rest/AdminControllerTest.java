package io.github.myersadamk.quotive.api.adapter.rest;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.myersadamk.quotive.api.adapter.rest.controller.AdminController;
import io.github.myersadamk.quotive.api.adapter.rest.model.ExportQuotesRequest;
import io.github.myersadamk.quotive.config.SecurityConfig;
import io.github.myersadamk.quotive.domain.TestDomainConfigurations;
import io.github.myersadamk.quotive.domain.label.taxonomy.DuplicateConfidence;
import io.github.myersadamk.quotive.domain.label.taxonomy.DuplicateIssueType;
import io.github.myersadamk.quotive.domain.label.taxonomy.LabelNotFoundException;
import io.github.myersadamk.quotive.domain.label.taxonomy.TaxonomyService;
import io.github.myersadamk.quotive.domain.label.taxonomy.model.DuplicatePair;
import io.github.myersadamk.quotive.domain.label.taxonomy.model.DuplicatePair.LabelSummary;
import io.github.myersadamk.quotive.domain.label.taxonomy.model.MergeResult;
import io.github.myersadamk.quotive.domain.label.taxonomy.model.TaxonomyHealth;
import io.github.myersadamk.quotive.domain.label.taxonomy.model.TaxonomyHealth.CategoryStats;
import io.github.myersadamk.quotive.domain.quote.BatchQuoteImporter;
import io.github.myersadamk.quotive.domain.quote.BundleExporter;
import io.github.myersadamk.quotive.domain.quote.normalize.QuoteNormalizationService;
import io.github.myersadamk.quotive.domain.quote.normalize.QuoteNormalizationService.NormalizationStats;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AdminController.class)
@Import({
    TestDomainConfigurations.class,
    TestDomainConfigurations.AuthConfiguration.class,
    TestDomainConfigurations.LabelingConfiguration.class,
    TestDomainConfigurations.NormalizationConfiguration.class,
    SecurityConfig.class
})
@WithMockUser(roles = "ADMIN")
class HealthTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void healthEndpoint_returnsOk() throws Exception {
        mockMvc.perform(get("/api/admin/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value("Admin API is running"));
    }
}

@WebMvcTest(AdminController.class)
@Import({
    TestDomainConfigurations.class,
    TestDomainConfigurations.AuthConfiguration.class,
    TestDomainConfigurations.LabelingConfiguration.class,
    SecurityConfig.class
})
@WithMockUser(roles = "ADMIN")
class ImportCsvTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BatchQuoteImporter batchQuoteImporter;

    @BeforeEach
    void resetMocks() {
        reset(batchQuoteImporter);
    }

    @Test
    void importCsv_withValidFile_returnsIngestionResult() throws Exception {
        var csvContent = "quote,author,category\n\"Test quote\",Test Author,test-tag";
        var csvFile = new MockMultipartFile("file", "quotes.csv", MediaType.TEXT_PLAIN_VALUE, csvContent.getBytes());
        var mockResult = new BatchQuoteImporter.Result(2, 0, 1, 2);
        when(batchQuoteImporter.importFromMultipartCsv(csvFile)).thenReturn(mockResult);

        mockMvc.perform(multipart("/api/admin/import/csv").file(csvFile))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inserted").value(2))
                .andExpect(jsonPath("$.failed").value(0))
                .andExpect(jsonPath("$.authorsCreated").value(1))
                .andExpect(jsonPath("$.authorsLinked").value(2));
    }

    @Test
    void importCsv_withEmptyFile_returnsBadRequest() throws Exception {
        var emptyFile = new MockMultipartFile("file", "empty.csv", MediaType.TEXT_PLAIN_VALUE, new byte[0]);
        mockMvc.perform(multipart("/api/admin/import/csv").file(emptyFile)).andExpect(status().isBadRequest());
    }

    @Test
    void importCsv_withNonCsvFile_returnsBadRequest() throws Exception {
        var txtFile = new MockMultipartFile("file", "data.txt", MediaType.TEXT_PLAIN_VALUE, "content".getBytes());
        mockMvc.perform(multipart("/api/admin/import/csv").file(txtFile)).andExpect(status().isBadRequest());
    }

    @Test
    void importCsv_whenServiceThrowsRuntimeException_returnsInternalServerError() throws Exception {
        var csvFile = new MockMultipartFile("file", "quotes.csv", MediaType.TEXT_PLAIN_VALUE, "data".getBytes());
        when(batchQuoteImporter.importFromMultipartCsv(csvFile)).thenThrow(new RuntimeException("Parse error"));
        mockMvc.perform(multipart("/api/admin/import/csv").file(csvFile)).andExpect(status().isInternalServerError());
    }

    @Test
    void importCsv_withMissingFileParameter_returnsBadRequest() throws Exception {
        // Simulate Swagger UI sending multipart request without selecting a file
        // The request has wrong parameter name, simulating missing required "file" parameter
        var wrongParamFile =
                new MockMultipartFile("wrongParam", "data.csv", MediaType.TEXT_PLAIN_VALUE, "data".getBytes());
        mockMvc.perform(multipart("/api/admin/import/csv").file(wrongParamFile))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$").value("Required file parameter 'file' is missing"));
    }
}

@WebMvcTest(AdminController.class)
@Import({
    TestDomainConfigurations.class,
    TestDomainConfigurations.AuthConfiguration.class,
    TestDomainConfigurations.LabelingConfiguration.class,
    SecurityConfig.class
})
@WithMockUser(roles = "ADMIN")
class ExportQuotesTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    BundleExporter bundleExporter;

    @BeforeEach
    void resetMocks() {
        reset(bundleExporter);
    }

    @Test
    void exportQuotes_returnsGzippedJson() throws Exception {
        var bundle = new BundleExporter.QuoteBundle("20260121.1", "2026-01-21T12:00:00Z", List.of(), List.of());
        var gzipped = new BundleExporter.GzippedExport(new byte[] {1, 2, 3}, "quotes-20260121.1.json.gz");
        when(bundleExporter.exportQuotes(eq(50000), eq(0), any(ExportQuotesRequest.class)))
                .thenReturn(bundle);
        when(bundleExporter.gzip(bundle)).thenReturn(gzipped);

        mockMvc.perform(post("/api/admin/export/quotes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/gzip"))
                .andExpect(header().string(
                                "Content-Disposition",
                                org.hamcrest.Matchers.containsString("quotes-20260121.1.json.gz")));
    }

    @Test
    void exportQuotes_withCustomLimitAndOffset_passesToService() throws Exception {
        var bundle = new BundleExporter.QuoteBundle("20260121.1", "2026-01-21T12:00:00Z", List.of(), List.of());
        var gzipped = new BundleExporter.GzippedExport(new byte[] {1, 2, 3}, "quotes-20260121.1.json.gz");
        when(bundleExporter.exportQuotes(eq(1000), eq(5000), any(ExportQuotesRequest.class)))
                .thenReturn(bundle);
        when(bundleExporter.gzip(bundle)).thenReturn(gzipped);

        mockMvc.perform(post("/api/admin/export/quotes")
                        .param("limit", "1000")
                        .param("offset", "5000")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());

        verify(bundleExporter).exportQuotes(eq(1000), eq(5000), any(ExportQuotesRequest.class));
    }

    @Test
    void exportQuotes_withInvalidLimit_returnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/admin/export/quotes").param("limit", "0")).andExpect(status().isBadRequest());
    }

    @Test
    void exportQuotes_withNegativeOffset_returnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/admin/export/quotes").param("offset", "-1")).andExpect(status().isBadRequest());
    }

    @Test
    void exportQuotes_withLimitExceedingMaximum_returnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/admin/export/quotes").param("limit", "100001"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void exportQuotes_whenServiceThrows_returnsInternalServerError() throws Exception {
        when(bundleExporter.exportQuotes(anyInt(), anyInt(), any(ExportQuotesRequest.class)))
                .thenThrow(new RuntimeException("Export failed"));

        mockMvc.perform(post("/api/admin/export/quotes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isInternalServerError());
    }
}

@WebMvcTest(AdminController.class)
@Import({
    TestDomainConfigurations.class,
    TestDomainConfigurations.AuthConfiguration.class,
    TestDomainConfigurations.LabelingConfiguration.class,
    TestDomainConfigurations.TaxonomyConfiguration.class,
    SecurityConfig.class
})
@WithMockUser(roles = "ADMIN")
@DisplayName("Taxonomy Health Endpoint")
class TaxonomyHealthTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    TaxonomyService taxonomyService;

    @BeforeEach
    void resetMocks() {
        reset(taxonomyService);
    }

    @Test
    @DisplayName("should return taxonomy health statistics")
    void shouldReturnTaxonomyHealth() throws Exception {
        // Given
        var health = TaxonomyHealth.builder()
                .totalLabels(851)
                .embeddingCoverage(99.5)
                .suspectedDuplicates(12)
                .categories(List.of(new CategoryStats("mood", 98, 2), new CategoryStats("topic", 753, 10)))
                .build();
        when(taxonomyService.getTaxonomyHealth()).thenReturn(health);

        // When/Then
        mockMvc.perform(get("/api/admin/taxonomy/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalLabels").value(851))
                .andExpect(jsonPath("$.embeddingCoverage").value(99.5))
                .andExpect(jsonPath("$.suspectedDuplicates").value(12))
                .andExpect(jsonPath("$.categories").isArray())
                .andExpect(jsonPath("$.categories[0].name").value("mood"))
                .andExpect(jsonPath("$.categories[0].labelCount").value(98))
                .andExpect(jsonPath("$.categories[1].name").value("topic"));
    }

    @Test
    @DisplayName("should return error on service failure")
    void shouldHandleServiceError() throws Exception {
        // Given
        when(taxonomyService.getTaxonomyHealth()).thenThrow(new RuntimeException("Database error"));

        // When/Then
        mockMvc.perform(get("/api/admin/taxonomy/health"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").value("Database error"));
    }
}

@WebMvcTest(AdminController.class)
@Import({
    TestDomainConfigurations.class,
    TestDomainConfigurations.AuthConfiguration.class,
    TestDomainConfigurations.LabelingConfiguration.class,
    TestDomainConfigurations.TaxonomyConfiguration.class,
    SecurityConfig.class
})
@WithMockUser(roles = "ADMIN")
@DisplayName("Duplicate Pairs Endpoint")
class DuplicatePairsTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    TaxonomyService taxonomyService;

    @BeforeEach
    void resetMocks() {
        reset(taxonomyService);
    }

    @Test
    @DisplayName("should return duplicate pairs for a category")
    void shouldReturnDuplicatePairs() throws Exception {
        // Given
        var labelId1 = UUID.randomUUID();
        var labelId2 = UUID.randomUUID();
        var label1 = new LabelSummary(labelId1, "Morality", "topic");
        var label2 = new LabelSummary(labelId2, "Morals", "topic");
        var pair = DuplicatePair.builder()
                .label1(label1)
                .label2(label2)
                .issueType(DuplicateIssueType.DERIVATIONAL)
                .likelihood(DuplicateConfidence.HIGH)
                .quotesImpacted(42)
                .suggestedCanonical(label2)
                .build();

        when(taxonomyService.getDuplicatePairs("topic", DuplicateConfidence.HIGH))
                .thenReturn(List.of(pair));

        // When/Then
        mockMvc.perform(get("/api/admin/taxonomy/duplicate-pairs")
                        .param("category", "topic")
                        .param("confidence", "HIGH"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.category").value("topic"))
                .andExpect(jsonPath("$.confidence").value("HIGH"))
                .andExpect(jsonPath("$.pairs").isArray())
                .andExpect(jsonPath("$.pairs[0].label1.displayName").value("Morality"))
                .andExpect(jsonPath("$.pairs[0].label2.displayName").value("Morals"))
                .andExpect(jsonPath("$.pairs[0].issueType").value("DERIVATIONAL"))
                .andExpect(jsonPath("$.pairs[0].quotesImpacted").value(42))
                .andExpect(jsonPath("$.pairs[0].suggestedCanonical.displayName").value("Morals"));
    }

    @Test
    @DisplayName("should use default HIGH confidence when not specified")
    void shouldUseDefaultConfidence() throws Exception {
        // Given
        when(taxonomyService.getDuplicatePairs("mood", DuplicateConfidence.HIGH))
                .thenReturn(List.of());

        // When/Then
        mockMvc.perform(get("/api/admin/taxonomy/duplicate-pairs").param("category", "mood"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confidence").value("HIGH"))
                .andExpect(jsonPath("$.pairs").isEmpty());

        verify(taxonomyService).getDuplicatePairs("mood", DuplicateConfidence.HIGH);
    }

    @Test
    @DisplayName("should handle service errors gracefully")
    void shouldHandleServiceError() throws Exception {
        // Given
        when(taxonomyService.getDuplicatePairs("topic", DuplicateConfidence.HIGH))
                .thenThrow(new RuntimeException("Connection failed"));

        // When/Then
        mockMvc.perform(get("/api/admin/taxonomy/duplicate-pairs")
                        .param("category", "topic")
                        .param("confidence", "HIGH"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").value("Connection failed"));
    }
}

@WebMvcTest(AdminController.class)
@Import({
    TestDomainConfigurations.class,
    TestDomainConfigurations.AuthConfiguration.class,
    TestDomainConfigurations.LabelingConfiguration.class,
    TestDomainConfigurations.TaxonomyConfiguration.class,
    SecurityConfig.class
})
@WithMockUser(roles = "ADMIN")
@DisplayName("Merge Labels Endpoint")
class MergeLabelsTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    TaxonomyService taxonomyService;

    @Test
    @DisplayName("should merge labels successfully")
    void shouldMergeLabelsSuccessfully() throws Exception {
        // Given
        var duplicateId = UUID.randomUUID();
        var canonicalId = UUID.randomUUID();
        var result = MergeResult.success(canonicalId, "Morals", duplicateId, "Morality", 25, Instant.now());

        when(taxonomyService.mergeLabels(duplicateId, canonicalId)).thenReturn(result);

        // When/Then
        mockMvc.perform(post("/api/admin/taxonomy/merge")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                            {
                                "duplicateId": "%s",
                                "canonicalId": "%s"
                            }
                            """
                                        .formatted(duplicateId, canonicalId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.canonicalId").value(canonicalId.toString()))
                .andExpect(jsonPath("$.canonicalDisplayName").value("Morals"))
                .andExpect(jsonPath("$.quotesReassigned").value(25));
    }

    @Test
    @DisplayName("should return 404 when label not found")
    void shouldReturn404WhenLabelNotFound() throws Exception {
        // Given
        var duplicateId = UUID.randomUUID();
        var canonicalId = UUID.randomUUID();
        when(taxonomyService.mergeLabels(duplicateId, canonicalId)).thenThrow(new LabelNotFoundException(duplicateId));

        // When/Then
        mockMvc.perform(post("/api/admin/taxonomy/merge")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                            {
                                "duplicateId": "%s",
                                "canonicalId": "%s"
                            }
                            """
                                        .formatted(duplicateId, canonicalId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    @DisplayName("should return 400 when merging label into itself")
    void shouldReturn400WhenMergingIntoSelf() throws Exception {
        // Given
        var labelId = UUID.randomUUID();
        when(taxonomyService.mergeLabels(labelId, labelId))
                .thenThrow(new IllegalArgumentException("Cannot merge label into itself: " + labelId));

        // When/Then
        mockMvc.perform(post("/api/admin/taxonomy/merge")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                            {
                                "duplicateId": "%s",
                                "canonicalId": "%s"
                            }
                            """
                                        .formatted(labelId, labelId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error").value("Cannot merge label into itself: " + labelId));
    }

    @Test
    @DisplayName("should handle unexpected errors")
    void shouldHandleUnexpectedErrors() throws Exception {
        // Given
        var duplicateId = UUID.randomUUID();
        var canonicalId = UUID.randomUUID();
        when(taxonomyService.mergeLabels(duplicateId, canonicalId))
                .thenThrow(new RuntimeException("Unexpected failure"));

        // When/Then
        mockMvc.perform(post("/api/admin/taxonomy/merge")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                            {
                                "duplicateId": "%s",
                                "canonicalId": "%s"
                            }
                            """
                                        .formatted(duplicateId, canonicalId)))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error").value("Unexpected failure"));
    }
}

@WebMvcTest(AdminController.class)
@Import({
    TestDomainConfigurations.class,
    TestDomainConfigurations.AuthConfiguration.class,
    TestDomainConfigurations.NormalizationConfiguration.class,
    SecurityConfig.class
})
@WithMockUser(roles = "ADMIN")
@DisplayName("Quote Normalization Endpoint")
class QuoteNormalizationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    QuoteNormalizationService normalizationService;

    @Test
    @DisplayName("should normalize quotes and return statistics")
    void shouldNormalizeQuotes() throws Exception {
        // Given
        var stats = new NormalizationStats(100, 45, 12, 5);
        when(normalizationService.normalize(100)).thenReturn(stats);

        // When/Then
        mockMvc.perform(post("/api/admin/normalize/run")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"limit": 100}
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quotesProcessed").value(100))
                .andExpect(jsonPath("$.applied").value(45))
                .andExpect(jsonPath("$.pending").value(12))
                .andExpect(jsonPath("$.rejected").value(5));

        verify(normalizationService).normalize(100);
    }

    @Test
    @DisplayName("should handle service errors gracefully")
    void shouldHandleServiceError() throws Exception {
        // Given
        when(normalizationService.normalize(50)).thenThrow(new RuntimeException("Database error"));

        // When/Then
        mockMvc.perform(post("/api/admin/normalize/run")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"limit": 50}
                            """))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.quotesProcessed").value(0))
                .andExpect(jsonPath("$.applied").value(0))
                .andExpect(jsonPath("$.pending").value(0))
                .andExpect(jsonPath("$.rejected").value(0));
    }

    @Test
    @DisplayName("should normalize quotes with zero results")
    void shouldHandleNoResults() throws Exception {
        // Given
        var stats = new NormalizationStats(0, 0, 0, 0);
        when(normalizationService.normalize(10)).thenReturn(stats);

        // When/Then
        mockMvc.perform(post("/api/admin/normalize/run")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"limit": 10}
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quotesProcessed").value(0));

        verify(normalizationService).normalize(10);
    }
}
