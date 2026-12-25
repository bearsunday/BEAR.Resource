package sales;

import bear.resource.story.HttpStoryRunner;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.Map;
import org.jsoup.Jsoup;

/** A user of the API or of the pages. */
final class ApiUser {
    private ApiUser() {
    }

    static HttpStoryRunner of(int port, String accept) {
        return accept.contains("hal") ? ofApi(port) : new HttpStoryRunner(URI.create("http://localhost:" + port), Map.of("Accept", accept));
    }

    /** A script on a page of the application, which sends the CSRF token of its session in a header. */
    private static HttpStoryRunner ofApi(int port) {
        var cookies = new CookieManager();
        try (var http = HttpClient.newBuilder().cookieHandler(cookies).build()) {
            var page = http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/imports")).build(), BodyHandlers.ofString());
            var session = cookies.getCookieStore().getCookies().getFirst();

            return new HttpStoryRunner(URI.create("http://localhost:" + port + "/api"), Map.of(
                    "Accept", "application/hal+json",
                    "Cookie", session.getName() + '=' + session.getValue(),
                    "X-CSRF-TOKEN", Jsoup.parse(page.body()).select("[name=_csrf]").attr("value")));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }
}
