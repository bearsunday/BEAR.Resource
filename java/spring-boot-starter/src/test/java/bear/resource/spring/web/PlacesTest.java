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

/** The API and the pages of one application at once, below a context path. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = {
    "bear.resource.http.app=/api", "bear.resource.http.page=/", "server.servlet.context-path=/shop"})
class PlacesTest {
    @LocalServerPort
    private int port;

    private HttpResponse<String> send(String method, String path, String accept) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/shop" + path)).header("Accept", accept)
                .method(method, HttpRequest.BodyPublishers.noBody()).build();

        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void eachIsAtItsPlaceAndItsLinksLeadThere() throws Exception {
        assertThat(send("GET", "/event?title=a", "*/*").body()).contains("<h1>a</h1>");
        assertThat(send("GET", "/api/event?title=a", "*/*").body())
                .contains("\"self\":{\"href\":\"/shop/api/event?title=a\"}")
                .contains("\"rename\":{\"href\":\"/shop/api/event?title=a\",\"method\":\"put\"}")
                .contains("\"edit\":{\"href\":\"/shop/event?title=a\"}");
        assertThat(send("GET", "/api/named?tagId=1", "*/*").body())
                .contains("\"_embedded\":{\"tagName\":{\"name\":\"tag 1\",\"_links\":{\"self\":{\"href\":\"/shop/api/tag-name?tagId=1\"}}}}");
    }

    @Test
    void aPageHasTheSameLinksAsTheApi() throws Exception {
        assertThat(send("GET", "/event?title=a", "*/*").body())
                .contains("<form action=\"/shop/event?title=a\" method=\"post\" class=\"rename\">put</form>").contains("<a href=\"/shop/event?title=a\">edit</a>");
        assertThat(send("GET", "/event?title=over", "*/*").body()).contains("<h1>over</h1>").doesNotContain("rename").contains("edit");
        assertThat(send("GET", "/api/event?title=over", "*/*").body()).doesNotContain("rename").contains("\"edit\"");
    }

    @Test
    void aLocationIsAtThePlaceOfWhoAnswers() throws Exception {
        assertThat(send("PUT", "/api/event?title=a", "*/*").headers().firstValue("Location")).hasValue("/shop/api/event?title=a");
        assertThat(send("POST", "/event?title=a", "*/*").headers().firstValue("Location")).hasValue("/shop/event?title=a");
        assertThat(send("POST", "/event?title=away", "*/*").headers().firstValue("Location")).hasValue("https://example.com/");
    }

    /** Tomcat leaves out a header that is not ASCII. What is encoded stays as it is. */
    @Test
    void aLocationWrittenAsATextIsEncoded() throws Exception {
        assertThat(send("PUT", "/api/event?title=%E6%97%A5%20%F0%9F%98%80%0A%2541", "*/*").headers().firstValue("Location"))
                .hasValue("/shop/api/event?title=%E6%97%A5%20%F0%9F%98%80%0A%41");
    }

    /** Whatever the client says it takes. */
    @ParameterizedTest
    @CsvSource({
        "GET, /api/none, 404, application/json",
        "DELETE, /api/event, 405, application/json",
        "GET, /api/mistaken?uri=app://self/none, 500, application/json",
        "GET, /api/event, 400, application/hal+json",
        "GET, /event, 400, text/html",
        "DELETE, /event, 405, text/html",
    })
    void anErrorOfTheApiIsJsonAndOfAPageHtml(String method, String path, int code, String type) throws Exception {
        for (var accept : new String[] {"*/*", "text/html", "application/json"}) {
            var response = send(method, path, accept);
            assertThat(response.statusCode()).isEqualTo(code);
            assertThat(response.headers().firstValue("Content-Type").orElse("")).as(accept).startsWith(type);
        }
    }

    /** At the root there may be controllers that are not ours. */
    @Test
    void aPathOfNobodyIsAnsweredAsWithoutThisStarter() throws Exception {
        assertThat(send("GET", "/none", "text/html").headers().firstValue("Content-Type").orElse("")).startsWith("text/html");
        assertThat(send("GET", "/none", "*/*").headers().firstValue("Content-Type").orElse("")).startsWith("application/json");
    }
}
