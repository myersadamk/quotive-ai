package io.github.myersadamk.quotive.api.adapter.rest.controller;

import static net.logstash.logback.argument.StructuredArguments.kv;

import io.github.myersadamk.quotive.api.adapter.rest.model.ExportQuotesRequest;
import io.github.myersadamk.quotive.api.adapter.rest.model.NormalizationRunRequest;
import io.github.myersadamk.quotive.domain.label.LabelingMode;
import io.github.myersadamk.quotive.domain.label.taxonomy.DuplicateConfidence;
import io.github.myersadamk.quotive.domain.label.taxonomy.LabelEmbeddingService;
import io.github.myersadamk.quotive.domain.label.taxonomy.LabelNotFoundException;
import io.github.myersadamk.quotive.domain.label.taxonomy.TaxonomyService;
import io.github.myersadamk.quotive.domain.label.taxonomy.model.DuplicatePair;
import io.github.myersadamk.quotive.domain.quote.BatchQuoteImporter;
import io.github.myersadamk.quotive.domain.quote.BundleExporter;
import io.github.myersadamk.quotive.domain.quote.QuoteLabelingService;
import io.github.myersadamk.quotive.domain.quote.normalize.QuoteNormalizationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

/**
 * REST controller for administrative operations like CSV import and batch enrichment.
 *
 * <p>Endpoints for bulk data operations that bypass normal user workflows.
 */
@RestController
@RequestMapping("/api/admin")
@Validated
@Tag(name = "Admin", description = "Administrative operations: import, enrichment, and export")
public class AdminController {
    private static final Logger log = LoggerFactory.getLogger(AdminController.class);

    private final BatchQuoteImporter batchQuoteImporter;
    private final BundleExporter bundleExporter;
    private final QuoteLabelingService labelingService;
    private final LabelEmbeddingService labelEmbeddingService;
    private final TaxonomyService taxonomyService;
    private final QuoteNormalizationService normalizationService;

    public AdminController(
            BatchQuoteImporter batchQuoteImporter,
            BundleExporter bundleExporter,
            QuoteLabelingService labelingService,
            LabelEmbeddingService labelEmbeddingService,
            TaxonomyService taxonomyService,
            QuoteNormalizationService normalizationService) {
        this.batchQuoteImporter = batchQuoteImporter;
        this.bundleExporter = bundleExporter;
        this.labelingService = labelingService;
        this.labelEmbeddingService = labelEmbeddingService;
        this.taxonomyService = taxonomyService;
        this.normalizationService = normalizationService;
    }

    /**
     * Import quotes from CSV file upload.
     *
     * <p>Expected CSV format: quote,author,category
     * <p>Returns ingestion statistics including quote IDs.
     *
     * @param file CSV file (multipart upload)
     * @return IngestionResult with quote IDs and statistics
     */
    @Operation(
            summary = "Import quotes from CSV",
            description =
                    """
                    Upload a CSV file with quote data. Column names are case-insensitive.

                    **Required columns:**
                    - `text` - the quote text
                    - `authorname` - author name

                    **Optional columns:**
                    - `sourcetitle` - title of the source work
                    - `sourceyear` - publication year (integer)
                    - `lang` - language code (e.g., "en")
                    - `authorbio` - author biography
                    - `authorbirthyear` - author birth year
                    - `authordeathyear` - author death year

                    Any additional columns are captured as key-value metadata.
                    """)
    @PostMapping(value = "/import/csv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<BatchQuoteImporter.Result> importCsv(@RequestParam("file") MultipartFile file) {

        if (file.isEmpty()) {
            return ResponseEntity.badRequest().build();
        }

        final var originalFilename = file.getOriginalFilename();
        if (originalFilename == null || !originalFilename.endsWith(".csv")) {
            return ResponseEntity.badRequest().build();
        }

        try {
            return ResponseEntity.ok(batchQuoteImporter.importFromMultipartCsv(file));
        } catch (Exception e) {
            log.error("CSV import failed", kv("filename", originalFilename), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(BatchQuoteImporter.Result.failure(e.getMessage()));
        }
    }

    /**
     * Trigger labeling for quotes based on specified criteria.
     *
     * <p>Applies AI labeling to quotes for selected pillars.
     * Use include/exclude to control which pillars are processed.
     *
     * @param request labeling request with pillars, mode, and limit
     * @return labeling statistics
     */
    @Operation(
            summary = "Enrich quotes with AI labels",
            description = "Apply LLM-based labeling to quotes for specified taxonomy pillars")
    @PostMapping("/enrich/label")
    public ResponseEntity<LabelEnrichmentResponse> enrichLabel(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                            description = "Labeling configuration",
                            content =
                                    @Content(
                                            examples = {
                                                @ExampleObject(
                                                        name = "All pillars (default)",
                                                        summary = "Label all pillars for quotes missing labels",
                                                        value =
                                                                """
                                        {
                                          "includePillars": ["mood", "tone", "topic", "intent", "occasion"],
                                          "excludePillars": [],
                                          "mode": "MISSING_ONLY",
                                          "limit": 100
                                        }
                                        """),
                                                @ExampleObject(
                                                        name = "Specific pillars only",
                                                        summary = "Label only mood and tone pillars",
                                                        value =
                                                                """
                                        {
                                          "includePillars": ["mood", "tone"],
                                          "excludePillars": [],
                                          "mode": "MISSING_ONLY",
                                          "limit": 50
                                        }
                                        """),
                                                @ExampleObject(
                                                        name = "Exclude pillars",
                                                        summary = "Label all except sentiment and era",
                                                        value =
                                                                """
                                        {
                                          "includePillars": [],
                                          "excludePillars": ["sentiment", "era"],
                                          "mode": "MISSING_ONLY",
                                          "limit": 100
                                        }
                                        """),
                                                @ExampleObject(
                                                        name = "Relabel all quotes",
                                                        summary = "Force relabel all quotes (ignores existing labels)",
                                                        value =
                                                                """
                                        {
                                          "includePillars": [],
                                          "excludePillars": [],
                                          "mode": "ALL",
                                          "limit": 500
                                        }
                                        """),
                                                @ExampleObject(
                                                        name = "Bulk processing",
                                                        summary = "Process large batch of quotes",
                                                        value =
                                                                """
                                        {
                                          "includePillars": ["mood", "tone", "topic", "intent", "occasion"],
                                          "excludePillars": [],
                                          "mode": "MISSING_ONLY",
                                          "limit": 490000
                                        }
                                        """)
                                            }))
                    @RequestBody
                    LabelEnrichmentRequest request) {

        log.info(
                "Label enrichment request received",
                kv("mode", request.mode()),
                kv("limit", request.limit()),
                kv("includePillars", request.includePillars()),
                kv("excludePillars", request.excludePillars()));

        try {
            var stats = labelingService.label(
                    request.includePillarsOrEmpty(),
                    request.excludePillarsOrEmpty(),
                    request.modeOrDefault(),
                    request.limitOrDefault());
            return ResponseEntity.ok(new LabelEnrichmentResponse(
                    stats.quotesProcessed(), stats.labelsAssigned(), stats.newLabelsCreated(), stats.failures(), null));
        } catch (Exception e) {
            log.error("Label enrichment failed", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new LabelEnrichmentResponse(0, 0, 0, 0, e.getMessage()));
        }
    }

    /**
     * Request body for label enrichment endpoint.
     *
     * @param includePillars pillars to label (null/empty = all pillars)
     * @param excludePillars pillars to skip (applied after include)
     * @param mode MISSING_ONLY (default) or ALL
     * @param limit maximum quotes to process (null = no limit)
     */
    @Schema(description = "Label enrichment request")
    public record LabelEnrichmentRequest(
            @Schema(
                            description = "Pillars to label (empty = all pillars)",
                            example = "[\"mood\", \"tone\", \"topic\", \"audience\", \"style\"]")
                    List<String> includePillars,
            @Schema(description = "Pillars to skip (applied after include)", example = "[]")
                    List<String> excludePillars,
            @Schema(description = "MISSING_ONLY skips already-labeled quotes; ALL re-labels everything")
                    LabelingMode mode,
            @Schema(description = "Maximum quotes to process", example = "100") Integer limit) {

        public List<String> includePillarsOrEmpty() {
            return includePillars != null ? includePillars : List.of();
        }

        public List<String> excludePillarsOrEmpty() {
            return excludePillars != null ? excludePillars : List.of();
        }

        public LabelingMode modeOrDefault() {
            return mode != null ? mode : LabelingMode.MISSING_ONLY;
        }

        public int limitOrDefault() {
            return limit != null ? limit : Integer.MAX_VALUE;
        }
    }

    /**
     * Health check for admin endpoints.
     * TODO: this could be made into an actuator endpoint.
     */
    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("Admin API is running");
    }

    /**
     * Export labeled quotes as a gzip-compressed JSON bundle.
     *
     * <p>Returns a versioned bundle suitable for mobile app consumption.
     * The filename includes the bundle version for cache-busting.
     *
     * <p>Optional filters:
     * <ul>
     *   <li>maxCharacterCount - exclude quotes longer than N characters</li>
     *   <li>includePillars - only export these pillars; quotes must have labels in ALL</li>
     *   <li>excludeLabels - exclude quotes with specific labels (e.g., domain.literature)</li>
     * </ul>
     *
     * @param limit maximum quotes to export (1-100000, default 50000)
     * @param offset starting position for pagination (default 0)
     * @param filters optional filtering criteria
     * @return gzip-compressed JSON bundle as downloadable file
     */
    @Operation(
            summary = "Export quotes bundle",
            description =
                    """
            Download gzip-compressed JSON bundle of labeled quotes with optional filtering.

            Filters:
            - **maxCharacterCount**: Exclude quotes with text longer than N characters
            - **includePillars**: Only export these pillars. Quotes must have at least one label in EACH
              specified pillar. Output labels filtered to only included pillars. Empty = all pillars.
            - **excludeLabels**: Exclude quotes that have any of these specific labels.
              Each exclusion specifies a pillar and a non-empty list of label values.
            """)
    @PostMapping("/export/quotes")
    public ResponseEntity<byte[]> exportQuotes(
            @RequestParam(defaultValue = "50000") @Min(1) @Max(100000) int limit,
            @RequestParam(defaultValue = "0") @PositiveOrZero int offset,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                            description = "Optional filtering criteria",
                            content =
                                    @Content(
                                            examples = {
                                                @ExampleObject(
                                                        name = "No filters",
                                                        summary = "Export all labeled quotes",
                                                        value = "{}"),
                                                @ExampleObject(
                                                        name = "Character limit only",
                                                        summary = "Exclude quotes over 280 characters",
                                                        value =
                                                                """
                                        {"maxCharacterCount": 280}
                                        """),
                                                @ExampleObject(
                                                        name = "Specific pillars",
                                                        summary = "Export only mood and topic; require both",
                                                        value =
                                                                """
                                        {
                                          "includePillars": ["mood", "topic"]
                                        }
                                        """),
                                                @ExampleObject(
                                                        name = "Exclude boring labels",
                                                        summary = "Exclude domain.literature and domain.poetry",
                                                        value =
                                                                """
                                        {
                                          "excludeLabels": [
                                            {"pillar": "domain", "labels": ["literature", "poetry"]}
                                          ]
                                        }
                                        """),
                                                @ExampleObject(
                                                        name = "Combined filters",
                                                        summary =
                                                                "Max 280 chars, require mood+topic, exclude literature",
                                                        value =
                                                                """
                                        {
                                          "maxCharacterCount": 280,
                                          "includePillars": ["mood", "topic"],
                                          "excludeLabels": [
                                            {"pillar": "domain", "labels": ["literature"]}
                                          ]
                                        }
                                        """)
                                            }))
                    @RequestBody(required = false)
                    @Valid
                    ExportQuotesRequest filters) {

        var effectiveFilters = filters != null ? filters : new ExportQuotesRequest(null, null, null);

        log.info(
                "Quote bundle export requested",
                kv("limit", limit),
                kv("offset", offset),
                kv("maxCharacterCount", effectiveFilters.maxCharacterCount()),
                kv("includePillars", effectiveFilters.includePillars()),
                kv("excludeLabels", effectiveFilters.excludeLabels()));

        try {
            var bundle = bundleExporter.exportQuotes(limit, offset, effectiveFilters);
            var gzipped = bundleExporter.gzip(bundle);

            log.info(
                    "Quote bundle exported",
                    kv("version", bundle.version()),
                    kv("quoteCount", bundle.quotes().size()),
                    kv("labelCount", bundle.labels().size()),
                    kv("compressedSize", gzipped.size()));

            return gzipResponse(gzipped);
        } catch (Exception e) {
            log.error("Quote export failed", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Export taxonomy with pillar metadata as a gzip-compressed JSON bundle.
     *
     * <p>Returns the full taxonomy including pillar displayNames, descriptions,
     * and allowed values. Useful for mobile filtering UI.
     *
     * @return gzip-compressed JSON with taxonomy metadata
     */
    @Operation(
            summary = "Export taxonomy",
            description = "Download gzip-compressed JSON of pillar taxonomy with metadata")
    @GetMapping("/export/taxonomy")
    public ResponseEntity<byte[]> exportTaxonomy() {
        try {
            var taxonomy = bundleExporter.exportTaxonomy();
            var gzipped = bundleExporter.gzip(taxonomy);

            log.info(
                    "Taxonomy exported",
                    kv("version", taxonomy.version()),
                    kv("pillarCount", taxonomy.pillars().size()),
                    kv("compressedSize", gzipped.size()));

            return gzipResponse(gzipped);
        } catch (Exception e) {
            log.error("Taxonomy export failed", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    // ==================== Taxonomy Embedding Operations ====================

    /**
     * Backfill embeddings for labels that don't have them yet.
     *
     * <p>Generates embeddings for all labels missing from the label_embedding table.
     * This is useful after adding new labels or when running initial setup.
     *
     * @return backfill result with counts of success/failure
     */
    @Operation(
            summary = "Backfill label embeddings",
            description = "Generate embeddings for labels that don't have them. "
                    + "Uses mxbai-embed-large model via Ollama.")
    @PostMapping("/taxonomy/backfill-embeddings")
    public ResponseEntity<BackfillEmbeddingsResponse> backfillEmbeddings() {
        log.info("Label embedding backfill requested");

        try {
            var result = labelEmbeddingService.backfillMissing();
            return ResponseEntity.ok(new BackfillEmbeddingsResponse(result.success(), result.failed(), null));
        } catch (Exception e) {
            log.error("Label embedding backfill failed", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new BackfillEmbeddingsResponse(0, 0, e.getMessage()));
        }
    }

    /**
     * Find similar label pairs within a pillar for duplicate analysis.
     *
     * <p>Returns pairs of labels that exceed the effective similarity threshold.
     * These are candidates for merging during taxonomy cleanup.
     *
     * @param pillar the pillar to analyze
     * @param threshold optional custom threshold (uses dynamic threshold if not provided)
     * @return list of similar pairs with similarity scores
     */
    @Operation(
            summary = "Find similar label pairs",
            description = "Analyze a pillar for near-duplicate labels based on embedding similarity. "
                    + "Returns pairs above the threshold for potential merging.")
    @GetMapping("/taxonomy/similar-pairs")
    public ResponseEntity<SimilarPairsResponse> findSimilarPairs(
            @RequestParam String pillar, @RequestParam(required = false) Double threshold) {

        log.info("Similar pairs analysis requested", kv("pillar", pillar), kv("customThreshold", threshold));

        try {
            var pairs = threshold != null
                    ? labelEmbeddingService.findSimilarPairs(pillar, threshold)
                    : labelEmbeddingService.findSimilarPairs(pillar);

            double effectiveThreshold = labelEmbeddingService.getEffectiveSimilarityThreshold(pillar);

            var pairModels = pairs.stream()
                    .map(p -> new SimilarPairModel(
                            p.labelId1().toString(), p.labelId2().toString(), p.value1(), p.value2(), p.similarity()))
                    .toList();

            return ResponseEntity.ok(new SimilarPairsResponse(pillar, effectiveThreshold, threshold, pairModels, null));
        } catch (Exception e) {
            log.error("Similar pairs analysis failed", kv("pillar", pillar), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new SimilarPairsResponse(pillar, 0, threshold, List.of(), e.getMessage()));
        }
    }

    /**
     * Get embedding statistics for a pillar.
     *
     * @param pillar the pillar to get stats for
     * @return pillar statistics including embedding coverage and threshold
     */
    @Operation(
            summary = "Get pillar embedding stats",
            description = "Returns statistics about label embeddings for a pillar, "
                    + "including coverage and current effective threshold.")
    @GetMapping("/taxonomy/pillar-stats")
    public ResponseEntity<PillarStatsResponse> getPillarStats(@RequestParam String pillar) {
        try {
            var stats = labelEmbeddingService.getPillarStats(pillar);
            return ResponseEntity.ok(new PillarStatsResponse(
                    stats.pillar(),
                    stats.totalLabels(),
                    stats.embeddingCount(),
                    stats.effectiveThreshold(),
                    stats.cap(),
                    stats.isFullyCovered(),
                    null));
        } catch (Exception e) {
            log.error("Pillar stats failed", kv("pillar", pillar), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new PillarStatsResponse(pillar, 0, 0, 0, null, false, e.getMessage()));
        }
    }

    // ==================== Taxonomy Admin API ====================

    /**
     * Get overall taxonomy health statistics.
     *
     * <p>Returns aggregate statistics and per-category breakdowns including
     * total labels, embedding coverage, and suspected duplicates.
     *
     * @return taxonomy health statistics
     */
    @Operation(
            summary = "Get taxonomy health",
            description = "Returns overall taxonomy statistics including duplicate counts per category")
    @GetMapping("/taxonomy/health")
    public ResponseEntity<TaxonomyHealthResponse> getTaxonomyHealth() {
        try {
            var health = taxonomyService.getTaxonomyHealth();
            var categories = health.categories().stream()
                    .map(c -> new CategoryStatsModel(c.name(), c.labelCount(), c.duplicatePairs()))
                    .toList();
            return ResponseEntity.ok(new TaxonomyHealthResponse(
                    health.totalLabels(), health.embeddingCoverage(), health.suspectedDuplicates(), categories, null));
        } catch (Exception e) {
            log.error("Taxonomy health check failed", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new TaxonomyHealthResponse(0, 0, 0, List.of(), e.getMessage()));
        }
    }

    /**
     * Get duplicate label pairs for a category at a confidence level.
     *
     * <p>Returns pairs of labels that are suspected duplicates, classified by
     * issue type (TYPO, SINGULAR_PLURAL, SEMANTIC, etc.) with suggested canonicals.
     *
     * @param category the category to analyze (e.g., "topic", "mood")
     * @param confidence minimum confidence level (VERY_HIGH, HIGH, MEDIUM, LOW)
     * @return list of duplicate pairs with domain metadata
     */
    @Operation(
            summary = "Get duplicate label pairs",
            description = "Find suspected duplicate labels within a category at a minimum confidence level")
    @GetMapping("/taxonomy/duplicate-pairs")
    public ResponseEntity<DuplicatePairsResponse> getDuplicatePairs(
            @RequestParam String category, @RequestParam(defaultValue = "HIGH") DuplicateConfidence confidence) {

        log.info("Duplicate pairs analysis requested", kv("category", category), kv("confidence", confidence));

        try {
            var pairs = taxonomyService.getDuplicatePairs(category, confidence);
            var pairModels = pairs.stream().map(this::toDuplicatePairModel).toList();
            return ResponseEntity.ok(new DuplicatePairsResponse(category, confidence.name(), pairModels, null));
        } catch (Exception e) {
            log.error("Duplicate pairs analysis failed", kv("category", category), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new DuplicatePairsResponse(category, confidence.name(), List.of(), e.getMessage()));
        }
    }

    /**
     * Merge a duplicate label into a canonical label.
     *
     * <p>Reassigns all quotes from the duplicate to the canonical label,
     * then deletes the duplicate. This operation is transactional.
     *
     * @param request merge request with duplicate and canonical IDs
     * @return merge result with statistics
     */
    @Operation(
            summary = "Merge duplicate label",
            description = "Merge a duplicate label into a canonical label, reassigning all quotes")
    @PostMapping("/taxonomy/merge")
    public ResponseEntity<MergeResponse> mergeLabels(@RequestBody MergeRequest request) {

        log.info(
                "Label merge requested",
                kv("duplicateId", request.duplicateId()),
                kv("canonicalId", request.canonicalId()));

        try {
            var result = taxonomyService.mergeLabels(
                    UUID.fromString(request.duplicateId()), UUID.fromString(request.canonicalId()));
            return ResponseEntity.ok(new MergeResponse(
                    true,
                    result.canonicalId().toString(),
                    result.canonicalDisplayName(),
                    result.quotesReassigned(),
                    null));
        } catch (LabelNotFoundException e) {
            log.warn("Label not found for merge", kv("labelId", e.getLabelId()));
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(new MergeResponse(false, null, null, 0, e.getMessage()));
        } catch (IllegalArgumentException e) {
            log.warn("Invalid merge request", kv("error", e.getMessage()));
            return ResponseEntity.badRequest().body(new MergeResponse(false, null, null, 0, e.getMessage()));
        } catch (Exception e) {
            log.error("Label merge failed", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new MergeResponse(false, null, null, 0, e.getMessage()));
        }
    }

    private DuplicatePairModel toDuplicatePairModel(DuplicatePair pair) {
        return new DuplicatePairModel(
                new LabelSummaryModel(
                        pair.label1().id().toString(),
                        pair.label1().displayName(),
                        pair.label1().category()),
                new LabelSummaryModel(
                        pair.label2().id().toString(),
                        pair.label2().displayName(),
                        pair.label2().category()),
                pair.issueType().name(),
                pair.issueType().description(),
                pair.likelihood() != null ? pair.likelihood().name() : null,
                pair.quotesImpacted(),
                pair.suggestedCanonical() != null
                        ? new LabelSummaryModel(
                                pair.suggestedCanonical().id().toString(),
                                pair.suggestedCanonical().displayName(),
                                pair.suggestedCanonical().category())
                        : null);
    }

    private ResponseEntity<byte[]> gzipResponse(BundleExporter.GzippedExport gzipped) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + gzipped.filename() + "\"")
                .contentType(MediaType.parseMediaType("application/gzip"))
                .body(gzipped.data());
    }

    /**
     * Handle validation constraint violations as 400 Bad Request.
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<String> handleConstraintViolation(ConstraintViolationException ex) {
        return ResponseEntity.badRequest().body(ex.getMessage());
    }

    /**
     * Handle validation errors on @Valid @RequestBody as 400 Bad Request.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<String> handleMethodArgumentNotValid(MethodArgumentNotValidException ex) {
        var errors = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + ": " + e.getDefaultMessage())
                .collect(Collectors.joining(", "));
        return ResponseEntity.badRequest().body(errors);
    }

    /**
     * Handle missing multipart file parameters as 400 Bad Request.
     *
     * <p>Without this handler, {@code MissingServletRequestPartException} bubbles to Spring
     * Security's exception handling, which returns 403 Forbidden instead of 400 Bad Request.
     * This commonly occurs when using Swagger UI without selecting a file.
     */
    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<String> handleMissingServletRequestPart(MissingServletRequestPartException ex) {
        return ResponseEntity.badRequest()
                .body("Required file parameter '%s' is missing".formatted(ex.getRequestPartName()));
    }

    /**
     * Handle multipart parsing errors as 400 Bad Request.
     *
     * <p>Catches general multipart exceptions like max size exceeded or malformed requests.
     */
    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<String> handleMultipartException(MultipartException ex) {
        log.error("Multipart request processing failed", ex);
        return ResponseEntity.badRequest().body("File upload failed: " + ex.getMessage());
    }

    /**
     * Response model for label enrichment results.
     */
    public record LabelEnrichmentResponse(
            int quotesProcessed, int labelsAssigned, int newLabelsCreated, int failures, String error) {}

    /**
     * Response model for embedding backfill results.
     */
    @Schema(description = "Result of label embedding backfill operation")
    public record BackfillEmbeddingsResponse(
            @Schema(description = "Count of labels successfully embedded") int success,
            @Schema(description = "Count of labels that failed to embed") int failed,
            @Schema(description = "Error message if operation failed") String error) {}

    /**
     * Response model for similar pairs analysis.
     */
    @Schema(description = "Result of similar label pairs analysis")
    public record SimilarPairsResponse(
            @Schema(description = "Pillar that was analyzed") String pillar,
            @Schema(description = "Effective threshold used (dynamic if no custom threshold)")
                    double effectiveThreshold,
            @Schema(description = "Custom threshold if provided") Double customThreshold,
            @Schema(description = "List of similar label pairs") List<SimilarPairModel> pairs,
            @Schema(description = "Error message if operation failed") String error) {}

    /**
     * Model for a pair of similar labels.
     */
    @Schema(description = "A pair of semantically similar labels")
    public record SimilarPairModel(
            @Schema(description = "First label ID") String labelId1,
            @Schema(description = "Second label ID") String labelId2,
            @Schema(description = "First label value") String value1,
            @Schema(description = "Second label value") String value2,
            @Schema(description = "Cosine similarity (0-1)") double similarity) {}

    /**
     * Response model for pillar embedding statistics.
     */
    @Schema(description = "Statistics about label embeddings for a pillar")
    public record PillarStatsResponse(
            @Schema(description = "Pillar name") String pillar,
            @Schema(description = "Total labels in pillar") int totalLabels,
            @Schema(description = "Labels with embeddings") long embeddingCount,
            @Schema(description = "Current effective similarity threshold") double effectiveThreshold,
            @Schema(description = "Max values for capped pillars") Integer cap,
            @Schema(description = "True if all labels have embeddings") boolean fullyCovered,
            @Schema(description = "Error message if operation failed") String error) {}

    // ==================== Taxonomy Admin API Models ====================

    /**
     * Response model for taxonomy health check.
     */
    @Schema(description = "Overall taxonomy health statistics")
    public record TaxonomyHealthResponse(
            @Schema(description = "Total labels across all categories") int totalLabels,
            @Schema(description = "Percentage of labels with embeddings") double embeddingCoverage,
            @Schema(description = "Number of suspected duplicate pairs") int suspectedDuplicates,
            @Schema(description = "Per-category statistics") List<CategoryStatsModel> categories,
            @Schema(description = "Error message if operation failed") String error) {}

    /**
     * Per-category statistics within taxonomy health.
     */
    @Schema(description = "Statistics for a single category")
    public record CategoryStatsModel(
            @Schema(description = "Category name") String name,
            @Schema(description = "Label count in category") int labelCount,
            @Schema(description = "Suspected duplicate pairs") int duplicatePairs) {}

    /**
     * Response model for duplicate pairs analysis.
     */
    @Schema(description = "Result of duplicate label pairs analysis")
    public record DuplicatePairsResponse(
            @Schema(description = "Category that was analyzed") String category,
            @Schema(description = "Minimum confidence level used") String confidence,
            @Schema(description = "List of duplicate pairs") List<DuplicatePairModel> pairs,
            @Schema(description = "Error message if operation failed") String error) {}

    /**
     * Model for a duplicate label pair with domain metadata.
     */
    @Schema(description = "A pair of duplicate labels with classification")
    public record DuplicatePairModel(
            @Schema(description = "First label") LabelSummaryModel label1,
            @Schema(description = "Second label") LabelSummaryModel label2,
            @Schema(description = "Issue type code") String issueType,
            @Schema(description = "Human-readable issue description") String issueDescription,
            @Schema(description = "Confidence level (VERY_HIGH, HIGH, MEDIUM, LOW)") String likelihood,
            @Schema(description = "Total quotes impacted by merge") int quotesImpacted,
            @Schema(description = "Suggested canonical label") LabelSummaryModel suggestedCanonical) {}

    /**
     * Minimal label summary for duplicate pairs.
     */
    @Schema(description = "Label summary for duplicate pair display")
    public record LabelSummaryModel(
            @Schema(description = "Label UUID") String id,
            @Schema(description = "Display name") String displayName,
            @Schema(description = "Category") String category) {}

    /**
     * Trigger quote normalization to fix typographical errors.
     *
     * <p>Processes quotes through the normalization pipeline,
     * applying rule-based and LLM-based normalizations.
     *
     * @param request normalization request with limit
     * @return normalization statistics
     */
    @Operation(
            summary = "Normalize quote text",
            description =
                    """
            Fix typographical errors in quotes using hybrid rule-based + LLM pipeline.

            Applies normalizations for:
            - Curly/smart quotes → straight quotes
            - Em-dashes and en-dashes → hyphens
            - Ellipsis characters → three periods
            - Whitespace normalization
            - Punctuation spacing
            - Sentence case fixes

            normalizations with high confidence (≥0.9) are auto-applied.
            Lower confidence normalizations are marked PENDING for review.
            """)
    @PostMapping("/normalize/run")
    public ResponseEntity<QuoteNormalizationService.NormalizationStats> runNormalization(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                            description = "Normalization configuration",
                            content =
                                    @Content(
                                            examples = {
                                                @ExampleObject(
                                                        name = "Default batch",
                                                        summary = "Process 100 quotes",
                                                        value =
                                                                """
                                        {"limit": 100}
                                        """),
                                                @ExampleObject(
                                                        name = "Small batch",
                                                        summary = "Process 10 quotes for testing",
                                                        value =
                                                                """
                                        {"limit": 10}
                                        """)
                                            }))
                    @RequestBody
                    NormalizationRunRequest request) {
        try {
            var stats = normalizationService.normalize(request.limit());
            return ResponseEntity.ok(stats);
        } catch (Exception e) {
            log.error("Normalization failed", kv("limit", request.limit()), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new QuoteNormalizationService.NormalizationStats(0, 0, 0, 0));
        }
    }

    /**
     * Request model for label merge operation.
     */
    @Schema(description = "Request to merge a duplicate label into a canonical label")
    public record MergeRequest(
            @Schema(description = "UUID of duplicate label to be merged (will be deleted)") String duplicateId,
            @Schema(description = "UUID of canonical label to merge into (will receive quotes)") String canonicalId) {}

    /**
     * Response model for label merge operation.
     */
    @Schema(description = "Result of label merge operation")
    public record MergeResponse(
            @Schema(description = "True if merge succeeded") boolean success,
            @Schema(description = "UUID of canonical label") String canonicalId,
            @Schema(description = "Display name of canonical label") String canonicalDisplayName,
            @Schema(description = "Number of quotes reassigned") int quotesReassigned,
            @Schema(description = "Error message if operation failed") String error) {}
}
