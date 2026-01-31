package io.github.myersadamk.quotive.data.parse;

import com.fasterxml.jackson.databind.MappingIterator;
import com.fasterxml.jackson.dataformat.csv.CsvMapper;
import com.fasterxml.jackson.dataformat.csv.CsvSchema;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import java.io.IOException;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/**
 * CSV-based quote ingestion service.
 * Parses CSV files with two required columns: text and author.
 * All additional columns are captured as key-value metadata for extensible enrichment.
 *
 * <p>Features:
 * <ul>
 *   <li>Uses Jackson CSV for robust parsing</li>
 *   <li>Handles quoted fields with embedded commas</li>
 *   <li>Captures all additional CSV columns as context metadata</li>
 *   <li>Skips empty rows</li>
 *   <li>Case-insensitive column name matching</li>
 *   <li>Columns can be in any order (uses header row)</li>
 * </ul>
 *
 * <p>Required columns (case-insensitive):
 * <ul>
 *   <li>text - the quote text</li>
 *   <li>author - author name</li>
 * </ul>
 *
 * <p>Metadata columns (examples, any additional column is accepted):
 * <ul>
 *   <li>wikipedia_url - URL for author enrichment</li>
 *   <li>source_material - provenance information</li>
 *   <li>year - publication year</li>
 *   <li>Any other key-value pairs for provider-based enrichment</li>
 * </ul>
 */
@RequiredArgsConstructor
@Component
public class MultipartCsvParser implements Parser<MultipartFile> {

    private static final CsvMapper CSV_MAPPER = new CsvMapper();

    /** CSV column names that map to Quote fields */
    public enum CsvColumn {
        TEXT("text"),
        AUTHOR_NAME("authorname"),
        AUTHOR_BIO("authorbio"),
        AUTHOR_BIRTH_YEAR("authorbirthyear"),
        AUTHOR_DEATH_YEAR("authordeathyear"),
        SOURCE_TITLE("sourcetitle"),
        SOURCE_YEAR("sourceyear"),
        LANG("lang");

        private final String columnName;

        CsvColumn(String columnName) {
            this.columnName = columnName;
        }

        /** Get all known column names in lowercase */
        public static Set<String> allColumnNames() {
            return Set.of(
                    TEXT.columnName,
                    AUTHOR_NAME.columnName,
                    AUTHOR_BIO.columnName,
                    AUTHOR_BIRTH_YEAR.columnName,
                    AUTHOR_DEATH_YEAR.columnName,
                    SOURCE_TITLE.columnName,
                    SOURCE_YEAR.columnName,
                    LANG.columnName);
        }
    }

    private static final Set<String> KNOWN_COLUMNS = CsvColumn.allColumnNames();

    @Override
    public List<Quote> parse(MultipartFile file) {
        try {
            return parseCsv(file);
        } catch (IOException e) {
            throw new ParserInputException("Failed to parse CSV file: " + e.getMessage(), "csv", e);
        }
    }

    private List<Quote> parseCsv(MultipartFile file) throws IOException {
        List<Quote> quotes = new ArrayList<>();

        CsvSchema schema = CsvSchema.emptySchema().withHeader();
        MappingIterator<Map<String, String>> iterator =
                CSV_MAPPER.readerFor(Map.class).with(schema).readValues(file.getInputStream());

        while (iterator.hasNext()) {
            Map<String, String> row = iterator.next();
            if (isEmptyRow(row)) {
                continue;
            }
            // Normalize keys to lowercase for case-insensitive matching
            Map<String, String> normalizedRow = new HashMap<>();
            for (Map.Entry<String, String> entry : row.entrySet()) {
                normalizedRow.put(entry.getKey().toLowerCase(), entry.getValue());
            }
            quotes.add(parseRow(normalizedRow));
        }

        return quotes;
    }

    private boolean isEmptyRow(Map<String, String> row) {
        return row.values().stream().allMatch(v -> v == null || v.trim().isEmpty());
    }

    private Quote parseRow(Map<String, String> row) {
        String text = getRequiredField(row, CsvColumn.TEXT);
        String authorName = getRequiredField(row, CsvColumn.AUTHOR_NAME);

        Quote.Builder builder = Quote.builder().text(text).authorName(authorName);

        // Optional mapped fields
        String sourceTitle = row.get(CsvColumn.SOURCE_TITLE.columnName);
        if (sourceTitle != null) {
            builder.sourceTitle(sourceTitle);
        }

        String sourceYear = row.get(CsvColumn.SOURCE_YEAR.columnName);
        if (sourceYear != null) {
            try {
                builder.sourceYear(Integer.parseInt(sourceYear));
            } catch (NumberFormatException e) {
                // Skip invalid year
            }
        }

        String lang = row.get(CsvColumn.LANG.columnName);
        if (lang != null) {
            builder.lang(lang);
        }

        // Capture author metadata and remaining columns as context
        Map<String, String> context = new HashMap<>();

        // Author metadata with author.* prefix
        String authorBio = row.get(CsvColumn.AUTHOR_BIO.columnName);
        if (authorBio != null && !authorBio.trim().isEmpty()) {
            context.put("author.bio", authorBio);
        }

        String authorBirthYear = row.get(CsvColumn.AUTHOR_BIRTH_YEAR.columnName);
        if (authorBirthYear != null && !authorBirthYear.trim().isEmpty()) {
            context.put("author.birthYear", authorBirthYear);
        }

        String authorDeathYear = row.get(CsvColumn.AUTHOR_DEATH_YEAR.columnName);
        if (authorDeathYear != null && !authorDeathYear.trim().isEmpty()) {
            context.put("author.deathYear", authorDeathYear);
        }

        // Capture remaining unknown columns as context
        for (Map.Entry<String, String> entry : row.entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue();
            if (!KNOWN_COLUMNS.contains(key) && value != null && !value.trim().isEmpty()) {
                context.put(key, value);
            }
        }

        if (!context.isEmpty()) {
            builder.context(context);
        }

        return builder.build();
    }

    private String getRequiredField(Map<String, String> row, CsvColumn column) {
        String value = row.get(column.columnName);
        if (value == null || value.trim().isEmpty()) {
            throw new ParserInputException("Required field '" + column.columnName + "' is missing or empty", "csv");
        }
        return value;
    }
}
