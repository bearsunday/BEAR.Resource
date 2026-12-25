package sales;

import static org.assertj.core.api.Assertions.assertThat;
import static sales.StoryFixtures.fixture;

import bear.resource.UploadedFile;
import bear.resource.story.HttpStoryRunner;
import java.net.URI;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.context.TestPropertySource;

/** The stories through the _links of the API. */
@TestPropertySource(properties = "bear.resource.http.app=/api")
class ApiTest extends AbstractHttpTest {
    @Override
    String accept() {
        return "application/hal+json";
    }

    @Test
    void theLinksLeadFromTheUploadToTheCancel() {
        assertThat(upload(fixture("sales-20261217-cafe.csv")).view()).contains("\"importStatus\":\"waiting\"", "\"uploadedAt\":\"2026-12-18T01:01:00Z\"");
        runner.run();

        var list = manager.follow("app://self/imports#link=self:goImport?importId=" + UPLOADED + ",self:doCancelImport,self:goMonthList,self:goMonth?month=2026-12,self:goMonthList,self:goImportList");
        assertThat(list.code()).isEqualTo(200);
        assertThat(list.contentType()).startsWith("application/hal+json");
        assertThat(list.view()).doesNotContain(UPLOADED).contains("\"_links\"");
    }

    @Test
    void aRefusedFileGivesItsReason() {
        assertThat(upload(fixture("empty.csv")).view()).contains("\"reason\":\"empty\"");
        var large = upload(new UploadedFile("big.csv", "text/csv", new byte[4 * 1024 * 1024]));
        assertThat(large.code()).isEqualTo(400);
        assertThat(large.view()).contains("\"reason\":\"tooLarge\"");
    }

    /** The API takes a form too, which any site can make a browser send. */
    @Test
    void aFormOfAnotherSiteIsRefused() {
        var other = new HttpStoryRunner(URI.create("http://localhost:" + port + "/api"), Map.of("Accept", accept()));

        assertThat(other.send("POST", "/imports", Map.of()).code()).isEqualTo(403);
        assertThat(other.send("DELETE", "/import-cancel", Map.of("importId", FINISHED)).code()).isEqualTo(403);
        assertThat(manager.send("GET", "/import", Map.of("importId", FINISHED)).code()).isEqualTo(200);
    }

    @ParameterizedTest
    @CsvSource({
        "GET, /import, importId, x, 400",
        "GET, /month, month, 1999-01, 404",
        "GET, /import-cancel, importId, x, 405",
        "GET, /no-such-resource, id, 1, 404",
        "DELETE, /import-cancel, importId, " + WAITING + ", 409",
        "DELETE, /import-cancel, importId, " + FINISHED + ", 303",
    })
    void theCodeSaysWhatHappened(String method, String path, String name, String value, int code) {
        assertThat(manager.send(method, path, Map.of(name, value)).code()).isEqualTo(code);
    }
}
