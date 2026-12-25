package bear.resource.spring.files;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.Resource;
import bear.resource.ResourceUri;
import bear.resource.UploadedFile;
import bear.resource.spring.OversizedUpload;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** On a real Tomcat, which is what does not read the form. */
class OversizedUploadTest {
    private static final String LIMIT = "spring.servlet.multipart.max-file-size=1KB";

    @SpringBootApplication
    static class App {
    }

    @ResourceUri("app://self/upload")
    static class UploadResource {
        Resource<Map<String, Object>> onPost(UploadedFile file) {
            return Resource.ok(Map.of("size", file.content().length));
        }
    }

    @ResourceUri("page://self/upload")
    static class UploadPage {
        Resource<Void> onPost(UploadedFile file) {
            return Resource.conflict(Map.of("message", "read " + file.content().length));
        }
    }

    abstract static class OnTomcat {
        @LocalServerPort
        private int port;

        HttpResponse<String> upload(int size) throws Exception {
            var body = "--b\r\nContent-Disposition: form-data; name=\"file\"; filename=\"a.txt\"\r\n\r\n" + "x".repeat(size) + "\r\n--b--\r\n";
            var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/upload"))
                    .header("Content-Type", "multipart/form-data; boundary=b").header("Accept", "text/html, */*")
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build();

            return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
        }
    }

    @Nested
    @SpringBootTest(classes = App.class, webEnvironment = WebEnvironment.RANDOM_PORT, properties = {"bear.resource.http.app=/", LIMIT})
    class OnTheApi extends OnTomcat {
        @Test
        void aFileOverTheLimitIsRefusedWithAMessage() throws Exception {
            assertThat(upload(1000).body()).contains("\"size\":1000");
            var refused = upload(2000);

            assertThat(refused.statusCode()).isEqualTo(413);
            assertThat(refused.headers().firstValue("Content-Type")).hasValue("application/hal+json");
            assertThat(refused.body()).isEqualTo("{\"message\":\"The upload is too large\"}");
        }
    }

    @Nested
    @SpringBootTest(classes = App.class, webEnvironment = WebEnvironment.RANDOM_PORT,
            properties = {"bear.resource.http.page=/", LIMIT, "spring.messages.basename=messages,upload"})
    class OnAPageWithASentence extends OnTomcat {
        @Test
        void theProblemViewSaysIt() throws Exception {
            assertThat(upload(1000).body()).contains("<p>read 1000</p>");
            var refused = upload(2000);

            assertThat(refused.statusCode()).isEqualTo(413);
            assertThat(refused.body()).contains("<p>1KB までです</p>");
        }
    }

    @Nested
    @SpringBootTest(classes = App.class, webEnvironment = WebEnvironment.RANDOM_PORT, properties = {"bear.resource.http.page=/", LIMIT})
    class OnAPageWithoutASentence extends OnTomcat {
        @Test
        void itIsLeftToTheErrorPageOfSpring() throws Exception {
            var refused = upload(2000);

            assertThat(refused.statusCode()).isEqualTo(413);
            assertThat(refused.body()).contains("<h1>413</h1>");
        }
    }

    @Nested
    @SpringBootTest(classes = {App.class, OnAPageWithItsOwnAnswer.Own.class}, webEnvironment = WebEnvironment.RANDOM_PORT,
            properties = {"bear.resource.http.page=/", LIMIT})
    class OnAPageWithItsOwnAnswer extends OnTomcat {
        @Configuration
        static class Own {
            @Bean
            OversizedUpload oversizedUpload() {
                return () -> Resource.refused(400, Map.of("message", "own"));
            }
        }

        @Test
        void theBeanAnswers() throws Exception {
            var refused = upload(2000);

            assertThat(refused.statusCode()).isEqualTo(400);
            assertThat(refused.body()).contains("<p>own</p>");
        }
    }
}
