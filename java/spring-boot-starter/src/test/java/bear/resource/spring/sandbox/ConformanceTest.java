package bear.resource.spring.sandbox;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.ResourceClient;
import bear.resource.spring.HalRenderer;
import java.io.IOException;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The same requests to the same resources end as they do with the PHP client, which wrote {@code conformance.json}. */
@SpringBootTest
class ConformanceTest {
    private static final JsonMapper JSON = JsonMapper.shared();

    @Autowired
    private ResourceClient client;

    @Autowired
    private HalRenderer hal;

    static Stream<Named<JsonNode>> answers() throws IOException {
        try (var answers = ConformanceTest.class.getResourceAsStream("/conformance.json")) {
            // Without a router, PHP leaves the scheme and host of a link in its HAL; over HTTP a link is a path
            var paths = new String(answers.readAllBytes()).replace("\"href\": \"app://self/", "\"href\": \"/");

            return StreamSupport.stream(JSON.readTree(paths).spliterator(), false)
                    .map(answer -> Named.of(answer.get("uri").asString(), answer));
        }
    }

    @ParameterizedTest
    @MethodSource("answers")
    void answersAsPhpDoes(JsonNode answer) {
        var response = client.get(answer.get("uri").asString());

        assertThat(response.code()).isEqualTo(answer.get("code").asInt());
        assertThat(JSON.readTree(JSON.writeValueAsString(hal.render(response)))).isEqualTo(answer.get("hal"));
    }
}
