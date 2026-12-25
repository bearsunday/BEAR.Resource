package street;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import org.junit.jupiter.api.Test;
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

    private HttpResponse<String> read() throws Exception {
        try (var http = HttpClient.newHttpClient()) {
            var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/notice-feed"))
                    .header("Origin", "https://street.example").header("Sec-Fetch-Site", "cross-site").build();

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
