package bear.resource.openapi;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.openapi.shop.ShopApplication;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** The document is beside the API, at /openapi.json, where a rule for /api does not reach. */
class EnabledTest {
    @Nested
    @SpringBootTest(classes = ShopApplication.class, properties = "bear.resource.http.app=/api")
    @AutoConfigureMockMvc
    class ByDefault {
        @Test
        void itIsThere(@Autowired MockMvcTester http) {
            assertThat(http.get().uri("/openapi.json")).hasStatusOk();
        }
    }

    @Nested
    @SpringBootTest(classes = ShopApplication.class, properties = {"bear.resource.http.app=/api", "bear.resource.openapi.enabled=false"})
    @AutoConfigureMockMvc
    class TurnedOff {
        @Test
        void onlyTheApiIsThere(@Autowired MockMvcTester http) {
            assertThat(http.get().uri("/openapi.json")).hasStatus(404);
            assertThat(http.get().uri("/api/shop?shopId=1")).hasStatusOk();
        }
    }
}
