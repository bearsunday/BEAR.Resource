package lending;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.story.HttpStoryRunner;
import java.net.URI;
import java.util.Map;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.json.JsonMapper;

/** The API as HAL: the conditions go on in the links. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "bear.resource.http=app")
@Import(World.class)
@ActiveProfiles({"fake", "dev-login"})
class ApiHttpTest {
    @LocalServerPort
    private int port;

    @Test
    void theLinksCarryThePeriod() {
        var user = new HttpStoryRunner(URI.create("http://localhost:" + port), Map.of("Accept", "application/hal+json"));
        assertThat(user.send("GET", "/desk", Map.of()).code()).isEqualTo(401);
        var csrf = Jsoup.parse(user.send("GET", "/login", Map.of()).view()).select("[name=_csrf]").attr("value");
        user.send("POST", "/login", Map.of("id", "1", "_csrf", csrf));

        var list = user.follow("app://self/equipments#link=self:goEquipmentList?startOn=2026-01-26&category=event");
        assertThat(href(list, "goEquipmentList"))
                .isEqualTo("/equipments?category=EVENT&startOn=2026-01-26&endOn=2026-01-26&free=false{&keyword}");
        var tent = user.follow("app://self/equipments#link=self:goEquipmentList?startOn=2026-01-26,self:goEquipment?equipmentId=tent-1");
        assertThat(href(tent, "doReserve")).isEqualTo("/loans?equipmentId=tent-1&startOn=2026-01-26&endOn=2026-01-26");
        var now = user.follow("app://self/equipment?equipmentId=tent-1");
        assertThat(href(now, "doReserve")).isEqualTo("/loans?equipmentId=tent-1{&startOn,endOn}");
    }

    private static String href(HttpStoryRunner.Page page, String rel) {
        return JsonMapper.shared().readTree(page.view()).path("_links").path(rel).path("href").asString();
    }
}
