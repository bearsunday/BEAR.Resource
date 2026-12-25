package bear.resource.spring.files;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.Download;
import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceObserver;
import bear.resource.ResourceRegistry;
import bear.resource.ResourceUri;
import bear.resource.UploadedFile;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Profile;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@SpringBootTest(properties = {"bear.resource.http=app", "spring.profiles.active=prod"})
@AutoConfigureMockMvc
class FileTest {
    private static final byte[] BYTES = {1, 2, 3};

    @SpringBootApplication
    static class App {
    }

    @ResourceUri("app://self/folder")
    static class FolderResource {
        record Folder(String name) {
        }

        @Link(rel = "attach", href = "app://self/file{?name}", method = Method.POST)
        Resource<Folder> onGet() {
            return Resource.ok(new Folder("receipts"));
        }
    }

    @Profile("!prod")
    @ResourceUri("app://self/debug")
    static class DebugResource {
        Resource<Void> onGet() {
            return Resource.empty();
        }
    }

    @ResourceUri("app://self/checked")
    static class CheckedResource {
        @JsonSchema(params = "content.json")
        Resource<Map<String, Object>> onPut(String content, UploadedFile file) {
            return Resource.ok(Map.of("size", file.content().length));
        }
    }

    @ResourceUri("app://self/file")
    static class FileResource {
        Resource<Download> onGet() {
            return Resource.ok(new Download("領収書.pdf", "application/pdf", BYTES));
        }

        Resource<Map<String, Object>> onPost(String name, UploadedFile attachment) {
            return Resource.ok(Map.of("name", name, "file", attachment.fileName(), "size", attachment.content().length));
        }
    }

    @Autowired
    private MockMvcTester http;

    @Autowired
    private ResourceRegistry registry;

    @Autowired
    private ResourceClient.Options options;

    @Test
    void aFormSendsAFile() {
        assertThat(http.post().uri("/file").multipart().file(new MockMultipartFile("attachment", "領収書.pdf", "application/pdf", BYTES))
                .param("name", "receipts")).hasStatusOk().bodyJson().extractingPath("$.file").isEqualTo("領収書.pdf");
    }

    @Test
    void aFieldNoFileWasChosenForIsNotAFile() {
        assertThat(http.post().uri("/file").multipart().file(new MockMultipartFile("attachment", "", null, new byte[0]))
                .param("name", "receipts")).hasStatus(400);
    }

    @Test
    void aFileGoesWithTheFirstLinkThatPosts() {
        var client = new ResourceClient(registry, options.declared(ResourceObserver.NONE));
        var files = Map.of("attachment", new UploadedFile("a.pdf", "application/pdf", BYTES));

        assertThat(client.request(Method.GET, "app://self/folder#link=self:attach", Map.of(), files).content())
                .isEqualTo(Map.of("name", "receipts", "file", "a.pdf", "size", 3));
    }

    @Test
    void aDownloadIsSavedAndNeverShown() {
        var file = http.get().uri("/file").exchange();

        assertThat(file).hasStatusOk().hasHeader("Content-Type", "application/pdf").hasHeader("X-Content-Type-Options", "nosniff");
        assertThat(file.getResponse().getHeader("Content-Disposition"))
                .startsWith("attachment;").endsWith("filename*=UTF-8''%E9%A0%98%E5%8F%8E%E6%9B%B8.pdf");
        assertThat(file.getResponse().getContentAsByteArray()).isEqualTo(BYTES);
    }

    @Test
    void aProfileOfTheApplicationDecidesWhichResourcesThereAre() {
        assertThat(http.get().uri("/debug")).hasStatus(404);
    }

    @Test
    void aFileIsNoPartOfWhatTheSchemaChecks() {
        var file = new MockMultipartFile("file", "a.pdf", "application/pdf", new byte[100]);

        assertThat(http.put().uri("/checked").multipart().file(file).param("content", "ok")).hasStatusOk()
                .bodyJson().extractingPath("$._links.self.href").isEqualTo("/checked");
        assertThat(http.put().uri("/checked").multipart().file(file).param("content", "too long")).hasStatus(400);
    }
}
