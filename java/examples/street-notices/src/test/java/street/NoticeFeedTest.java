package street;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.Method;
import bear.resource.ResourceClient;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The notice feed as the homepage of the shopping street reads it: from another site, over the pages. */
class NoticeFeedTest extends AbstractStreetTest {
    @LocalServerPort
    private int port;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private ResourceClient client;

    private HttpResponse<String> read() throws Exception {
        return read("/notice-feed", "\"none\"");
    }

    private HttpResponse<String> read(String path, String etag) throws Exception {
        try (var http = HttpClient.newHttpClient()) {
            var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                    .header("Origin", "https://street.example").header("Sec-Fetch-Site", "cross-site").header("If-None-Match", etag).build();

            return http.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }

    private static JsonNode json(HttpResponse<String> response) {
        return JsonMapper.shared().readTree(response.body());
    }

    @Test
    void anotherSiteReadsTheNewestTenWithoutTheirBody() throws Exception {
        var response = read();

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Access-Control-Allow-Origin")).contains("*");
        assertThat(response.headers().firstValue("Content-Type").orElse("")).startsWith("application/hal+json");
        assertThat(json(response).path("notices")).hasSize(10);
        assertThat(json(response).at("/notices/0").propertyNames()).containsExactlyInAnyOrder("noticeId", "title", "postedAt", "shops");
    }

    @Test
    void theHomepageAsksEachTimeAndGetsNothingNewUntilAWrite() throws Exception {
        var etag = read().headers().firstValue("ETag").orElseThrow();
        var same = read("/notice-feed", etag);
        assertThat(same.statusCode()).isEqualTo(304);
        assertThat(same.body()).isEmpty();
        assertThat(same.headers().allValues("Cache-Control")).containsExactly("private, no-cache");
        assertThat(same.headers().allValues("ETag")).containsExactly(etag);

        client.request(Method.DELETE, "app://self/notice-delete", Map.of("noticeId", YEAR_END));

        assertThat(read("/notice-feed", etag).statusCode()).isEqualTo(200);
    }

    /** The state they show is kept and has an ETag, but they are drawn for one reader, with a token in the forms. */
    @ParameterizedTest
    @ValueSource(strings = {"/notices", "/notice?noticeId=" + YEAR_END, "/shop?shopId=1", "/shops", "/office-notices"})
    void theOtherPagesAreNotStoredByABrowser(String path) throws Exception {
        for (var time = 1; time <= 2; time++) {
            var page = read(path, "*");
            assertThat(page.statusCode()).isEqualTo(200);
            assertThat(page.headers().map()).doesNotContainKeys("etag", "last-modified");
            assertThat(page.headers().firstValue("Cache-Control").orElse("")).contains("no-store");
        }
    }

    @Test
    void theLinkOpensTheNoticeForShoppers() throws Exception {
        var link = json(read()).at("/_links/goNotice");
        assertThat(link.path("templated").asBoolean()).isTrue();
        assertThat(link.path("href").asString()).isEqualTo("/notice{?noticeId}");

        var notice = browser("text/html").send("GET", "/notice", Map.of("noticeId", YEAR_END));
        assertThat(notice.view()).contains("<h1 class=\"title\">年末年始のお休み</h1>");
    }

    @Test
    void noNoticeMakesAnEmptyFeed() throws Exception {
        jdbc.sql("DELETE FROM notice_shops").update();
        jdbc.sql("DELETE FROM notices").update();

        assertThat(read().statusCode()).isEqualTo(200);
        assertThat(json(read()).path("notices").isArray()).isTrue();
        assertThat(json(read()).path("notices")).isEmpty();
    }
}
