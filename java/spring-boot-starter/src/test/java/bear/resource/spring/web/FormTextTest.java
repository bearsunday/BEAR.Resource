package bear.resource.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

/** What the server decodes of a text, with a real one. The text has at most five characters. */
@SpringBootTest(properties = "bear.resource.http.app=/", webEnvironment = WebEnvironment.RANDOM_PORT)
class FormTextTest {
    private static final String FORM = "application/x-www-form-urlencoded";

    @LocalServerPort
    private int port;

    private HttpResponse<String> send(String type, String body) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/tagged"))
                .header("Content-Type", type).POST(HttpRequest.BodyPublishers.ofString(body)).build();

        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
    }

    /** As {@code <textarea maxlength="5">} counts it. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        FORM + " | tagIds=1&text=ab%0D%0Acd",
        "multipart/form-data; boundary=x | --x~Content-Disposition: form-data; name=\"tagIds\"~~1~--x~Content-Disposition: form-data; name=\"text\"~~ab~cd~--x--~",
    })
    void theEndOfALineOfAFormIsOneCharacter(String type, String body) throws Exception {
        var answer = send(type, body.replace("~", "\r\n"));

        assertThat(answer.statusCode()).as(answer.body()).isEqualTo(200);
        assertThat(answer.body()).contains("\"text\":\"ab\\ncd\"");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        FORM + " | tagIds=1&text=a%00b",
        "application/json | {\"tagIds\": [1], \"text\": \"a\\u0000b\"}",
        FORM + " | tagIds=1&text=a%FFb",
        FORM + ";charset=Shift_JIS | tagIds=1&text=%82%A0%FF",
        FORM + " | tagIds=1&text=a%ZZ",
    })
    void aTextNoOneCanEnterIsRefused(String type, String body) throws Exception {
        assertThat(send(type, body).statusCode()).isEqualTo(400);
    }

    @Test
    void aProgramThatSendsJsonKeepsItsLines() throws Exception {
        assertThat(send("application/json", "{\"tagIds\": [1], \"text\": \"a\\r\\nb\"}").body()).contains("\"text\":\"a\\r\\nb\"");
    }
}
