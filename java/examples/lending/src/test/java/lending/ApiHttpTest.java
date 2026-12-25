package lending;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.story.HttpStoryRunner;
import java.io.IOException;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.Map;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.json.JsonMapper;

/** The API as HAL: the conditions go on in the links. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "bear.resource.http.app=/api")
@Import(World.class)
@ActiveProfiles({"fake", "dev-login"})
class ApiHttpTest {
    @LocalServerPort
    private int port;

    @Test
    void theLinksCarryThePeriod() throws Exception {
        assertThat(new HttpStoryRunner(uri("/api"), Map.of()).send("GET", "/desk", Map.of()).code()).isEqualTo(401);
        var user = signedIn();

        var list = user.follow("app://self/equipments#link=self:goEquipmentList?startOn=2026-01-26&category=event");
        assertThat(href(list, "goEquipmentList"))
                .isEqualTo("/api/equipments?category=EVENT&startOn=2026-01-26&endOn=2026-01-26&free=false{&keyword}");
        var tent = user.follow("app://self/equipments#link=self:goEquipmentList?startOn=2026-01-26,self:goEquipment?equipmentId=tent-1");
        assertThat(href(tent, "doReserve")).isEqualTo("/api/loans?equipmentId=tent-1&startOn=2026-01-26&endOn=2026-01-26");
        var now = user.follow("app://self/equipment?equipmentId=tent-1");
        assertThat(href(now, "doReserve")).isEqualTo("/api/loans?equipmentId=tent-1{&startOn,endOn}");
    }

    /** The pages, where one signs in, are not below the API. */
    private HttpStoryRunner signedIn() throws IOException, InterruptedException {
        var cookies = new CookieManager();
        var http = HttpClient.newBuilder().cookieHandler(cookies).build();
        var page = http.send(HttpRequest.newBuilder(uri("/login")).build(), BodyHandlers.ofString()).body();
        var csrf = Jsoup.parse(page).select("[name=_csrf]").attr("value");
        http.send(HttpRequest.newBuilder(uri("/login")).header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("id=1&_csrf=" + csrf)).build(), BodyHandlers.discarding());

        return new HttpStoryRunner(uri("/api"), Map.of(
                "Accept", "application/hal+json",
                "Cookie", cookies.getCookieStore().getCookies().getFirst().toString().replace("\"", "")));
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private static String href(HttpStoryRunner.Page page, String rel) {
        return JsonMapper.shared().readTree(page.view()).path("_links").path(rel).path("href").asString();
    }
}
