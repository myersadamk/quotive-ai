package io.github.myersadamk.quotive.data.parse;

import static org.assertj.core.api.Assertions.*;

import io.github.myersadamk.quotive.domain.quote.model.Quote;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

/**
 * Tests for MultipartCsvParser using Jackson's CSV parsing.
 * Tests various CSV formats including additional context columns.
 */
class MultipartCsvParserTest {
    private final MultipartCsvParser parser = new MultipartCsvParser();

    private static MockMultipartFile getMockMultipartFile(String csvContent) {
        return new MockMultipartFile("file", "quotes.csv", "text/csv", csvContent.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void parsesBasicCsvWithRequiredFields() {
        String csv =
                """
                text,authorName
                "To be or not to be","William Shakespeare"
                "I think therefore I am","René Descartes"
                """;

        List<Quote> quotes = parser.parse(getMockMultipartFile(csv));

        assertThat(quotes).hasSize(2);
        assertThat(quotes.get(0).text()).isEqualTo("To be or not to be");
        assertThat(quotes.get(0).authorName()).isEqualTo("William Shakespeare");
        assertThat(quotes.get(1).text()).isEqualTo("I think therefore I am");
        assertThat(quotes.get(1).authorName()).isEqualTo("René Descartes");
    }

    @Test
    void parsesCSVWithOptionalFields() {
        String csv =
                """
                text,authorName,sourceTitle,sourceYear,lang
                "To be or not to be","William Shakespeare","Hamlet",1603,"en"
                "Cogito, ergo sum","René Descartes","Discourse on the Method",1637,"la"
                """;

        List<Quote> quotes = parser.parse(getMockMultipartFile(csv));

        assertThat(quotes).hasSize(2);
        assertThat(quotes.get(0).text()).isEqualTo("To be or not to be");
        assertThat(quotes.get(0).authorName()).isEqualTo("William Shakespeare");
        assertThat(quotes.get(0).sourceTitle()).isEqualTo("Hamlet");
        assertThat(quotes.get(0).sourceYear()).isEqualTo(1603);
        assertThat(quotes.get(0).lang()).isEqualTo("en");
        assertThat(quotes.get(1).text()).isEqualTo("Cogito, ergo sum");
        assertThat(quotes.get(1).authorName()).isEqualTo("René Descartes");
        assertThat(quotes.get(1).sourceTitle()).isEqualTo("Discourse on the Method");
        assertThat(quotes.get(1).sourceYear()).isEqualTo(1637);
        assertThat(quotes.get(1).lang()).isEqualTo("la");
    }

    @Test
    void capturesAdditionalContextColumns() {
        String csv =
                """
                text,authorName,wikipedia_url,category,theme
                "To be or not to be","William Shakespeare","https://en.wikipedia.org/wiki/Hamlet","philosophy","existentialism"
                "I think therefore I am","René Descartes","https://en.wikipedia.org/wiki/René_Descartes","philosophy","epistemology"
                """;

        List<Quote> quotes = parser.parse(getMockMultipartFile(csv));

        assertThat(quotes).hasSize(2);
        // First quote
        assertThat(quotes.get(0).text()).isEqualTo("To be or not to be");
        assertThat(quotes.get(0).authorName()).isEqualTo("William Shakespeare");
        assertThat(quotes.get(0).context()).hasSize(3);
        assertThat(quotes.get(0).context())
                .containsEntry("wikipedia_url", "https://en.wikipedia.org/wiki/Hamlet")
                .containsEntry("category", "philosophy")
                .containsEntry("theme", "existentialism");
        // Second quote
        assertThat(quotes.get(1).text()).isEqualTo("I think therefore I am");
        assertThat(quotes.get(1).authorName()).isEqualTo("René Descartes");
        assertThat(quotes.get(1).context()).hasSize(3);
        assertThat(quotes.get(1).context())
                .containsEntry("wikipedia_url", "https://en.wikipedia.org/wiki/René_Descartes")
                .containsEntry("category", "philosophy")
                .containsEntry("theme", "epistemology");
    }

    @Test
    void capturesMixedContextAndStandardFields() {
        String csv =
                """
                text,authorName,sourceTitle,sourceYear,wikipedia_url,rating
                "To be or not to be","William Shakespeare","Hamlet",1603,"https://en.wikipedia.org/wiki/Hamlet","5"
                """;

        List<Quote> quotes = parser.parse(getMockMultipartFile(csv));

        assertThat(quotes).hasSize(1);
        assertThat(quotes.get(0).text()).isEqualTo("To be or not to be");
        assertThat(quotes.get(0).authorName()).isEqualTo("William Shakespeare");
        assertThat(quotes.get(0).sourceTitle()).isEqualTo("Hamlet");
        assertThat(quotes.get(0).sourceYear()).isEqualTo(1603);
        // wikipedia_url and rating should be in context
        assertThat(quotes.get(0).context()).hasSize(2);
        assertThat(quotes.get(0).context())
                .containsEntry("wikipedia_url", "https://en.wikipedia.org/wiki/Hamlet")
                .containsEntry("rating", "5");
    }

    @Test
    void handlesQuotedFieldsWithCommas() {
        String csv =
                """
                text,authorName,sourceTitle
                "Be yourself; everyone else is already taken","Oscar Wilde","The Importance of Being Earnest, Act 1"
                """;

        List<Quote> quotes = parser.parse(getMockMultipartFile(csv));

        assertThat(quotes).hasSize(1);
        assertThat(quotes.get(0).text()).isEqualTo("Be yourself; everyone else is already taken");
        assertThat(quotes.get(0).authorName()).isEqualTo("Oscar Wilde");
        assertThat(quotes.get(0).sourceTitle()).isEqualTo("The Importance of Being Earnest, Act 1");
    }

    @Test
    void skipsEmptyRows() {
        String csv =
                """
                text,authorName
                "To be or not to be","William Shakespeare"

                "I think therefore I am","René Descartes"
                """;

        List<Quote> quotes = parser.parse(getMockMultipartFile(csv));

        assertThat(quotes).hasSize(2);
    }

    @Test
    void contextMapIsEmptyWhenNoAdditionalColumns() {
        String csv =
                """
                text,authorName
                "To be or not to be","William Shakespeare"
                """;

        List<Quote> quotes = parser.parse(getMockMultipartFile(csv));

        assertThat(quotes).hasSize(1);
        assertThat(quotes.get(0).context()).isEmpty();
    }

    @Test
    void ignoresEmptyContextValues() {
        String csv =
                """
                text,authorName,wikipedia_url,category
                "To be or not to be","William Shakespeare","","philosophy"
                """;

        List<Quote> quotes = parser.parse(getMockMultipartFile(csv));

        assertThat(quotes).hasSize(1);
        assertThat(quotes.get(0).context()).hasSize(1);
        assertThat(quotes.get(0).context()).containsEntry("category", "philosophy");
        assertThat(quotes.get(0).context()).doesNotContainKey("wikipedia_url");
    }

    @Test
    void throwsExceptionWhenTextIsMissing() {
        String csv = """
                text,authorName
                "","William Shakespeare"
                """;

        assertThatThrownBy(() -> parser.parse(getMockMultipartFile(csv)))
                .isInstanceOf(ParserInputException.class)
                .hasMessageContaining("Required field 'text' is missing or empty");
    }

    @Test
    void throwsExceptionWhenAuthorNameIsMissing() {
        String csv = """
                text,authorName
                "To be or not to be",""
                """;

        assertThatThrownBy(() -> parser.parse(getMockMultipartFile(csv)))
                .isInstanceOf(ParserInputException.class)
                .hasMessageContaining("Required field 'authorname' is missing or empty");
    }

    @Test
    void exceptionIncludesFileExtensionInMessage() {
        String csv = """
                text,authorName
                "","William Shakespeare"
                """;

        assertThatThrownBy(() -> parser.parse(getMockMultipartFile(csv)))
                .isInstanceOf(ParserInputException.class)
                .hasMessageContaining("[csv]")
                .hasMessageContaining("Required field 'text' is missing or empty");
    }

    @Test
    void handlesInvalidSourceYear() {
        String csv =
                """
                text,authorName,sourceYear
                "To be or not to be","William Shakespeare","not-a-year"
                """;

        List<Quote> quotes = parser.parse(getMockMultipartFile(csv));

        assertThat(quotes).hasSize(1);
        assertThat(quotes.get(0).sourceYear()).isNull(); // Invalid year is skipped
    }

    @Test
    void parsesPartialOptionalFields() {
        String csv =
                """
                text,authorName,sourceTitle,lang
                "To be or not to be","William Shakespeare","Hamlet","en"
                """;

        List<Quote> quotes = parser.parse(getMockMultipartFile(csv));

        assertThat(quotes).hasSize(1);
        assertThat(quotes.get(0).text()).isEqualTo("To be or not to be");
        assertThat(quotes.get(0).authorName()).isEqualTo("William Shakespeare");
        assertThat(quotes.get(0).sourceTitle()).isEqualTo("Hamlet");
        assertThat(quotes.get(0).sourceYear()).isNull();
        assertThat(quotes.get(0).lang()).isEqualTo("en");
    }

    @Test
    void handlesColumnsInAnyOrder() {
        String csv =
                """
                authorName,sourceYear,text,lang,sourceTitle
                "William Shakespeare",1603,"To be or not to be","en","Hamlet"
                "René Descartes",1637,"I think therefore I am","la","Discourse on the Method"
                """;

        List<Quote> quotes = parser.parse(getMockMultipartFile(csv));

        assertThat(quotes).hasSize(2);
        assertThat(quotes.get(0).text()).isEqualTo("To be or not to be");
        assertThat(quotes.get(0).authorName()).isEqualTo("William Shakespeare");
        assertThat(quotes.get(0).sourceTitle()).isEqualTo("Hamlet");
        assertThat(quotes.get(0).sourceYear()).isEqualTo(1603);
        assertThat(quotes.get(0).lang()).isEqualTo("en");
    }

    @Test
    void handlesCaseInsensitiveColumnNames() {
        String csv =
                """
                TEXT,AuthorName,SourceTitle,SOURCEYEAR,LaNg
                "To be or not to be","William Shakespeare","Hamlet",1603,"en"
                """;

        List<Quote> quotes = parser.parse(getMockMultipartFile(csv));

        assertThat(quotes).hasSize(1);
        assertThat(quotes.get(0).text()).isEqualTo("To be or not to be");
        assertThat(quotes.get(0).authorName()).isEqualTo("William Shakespeare");
        assertThat(quotes.get(0).sourceTitle()).isEqualTo("Hamlet");
        assertThat(quotes.get(0).sourceYear()).isEqualTo(1603);
        assertThat(quotes.get(0).lang()).isEqualTo("en");
    }

    @Test
    void handlesCaseInsensitiveColumnNamesWithContext() {
        String csv =
                """
                TEXT,AuthorName,Wikipedia_URL,CATEGORY
                "To be or not to be","William Shakespeare","https://en.wikipedia.org/wiki/Hamlet","philosophy"
                """;

        List<Quote> quotes = parser.parse(getMockMultipartFile(csv));

        assertThat(quotes).hasSize(1);
        assertThat(quotes.get(0).text()).isEqualTo("To be or not to be");
        assertThat(quotes.get(0).authorName()).isEqualTo("William Shakespeare");
        assertThat(quotes.get(0).context()).hasSize(2);
        assertThat(quotes.get(0).context())
                .containsEntry("wikipedia_url", "https://en.wikipedia.org/wiki/Hamlet")
                .containsEntry("category", "philosophy");
    }

    @Test
    void handlesColumnsInAnyOrderWithContext() {
        String csv =
                """
                rating,authorName,category,text,wikipedia_url
                "5","William Shakespeare","philosophy","To be or not to be","https://en.wikipedia.org/wiki/Hamlet"
                """;

        List<Quote> quotes = parser.parse(getMockMultipartFile(csv));

        assertThat(quotes).hasSize(1);
        assertThat(quotes.get(0).text()).isEqualTo("To be or not to be");
        assertThat(quotes.get(0).authorName()).isEqualTo("William Shakespeare");
        assertThat(quotes.get(0).context()).hasSize(3);
        assertThat(quotes.get(0).context())
                .containsEntry("rating", "5")
                .containsEntry("category", "philosophy")
                .containsEntry("wikipedia_url", "https://en.wikipedia.org/wiki/Hamlet");
    }
}
