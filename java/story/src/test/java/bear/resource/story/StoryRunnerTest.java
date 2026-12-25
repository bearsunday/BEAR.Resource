package bear.resource.story;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bear.resource.Download;
import bear.resource.Link;
import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceRegistry;
import bear.resource.ResourceUri;
import bear.resource.UploadedFile;
import java.util.Map;
import org.junit.jupiter.api.Test;

class StoryRunnerTest {
    private static String received = "";

    @ResourceUri("app://self/start")
    static class Start {
        record Body(int id) {
        }

        @Link(rel = "doAttach", href = "app://self/file", method = Method.POST)
        Resource<Body> onGet() {
            return Resource.ok(new Body(1));
        }
    }

    @ResourceUri("app://self/file")
    static class File {
        Resource<Download> onGet() {
            return Resource.ok(new Download("a.pdf", "application/pdf", new byte[] {(byte) 0xff}));
        }

        Resource<Void> onPost(UploadedFile attachment) {
            received = attachment.fileName() + ' ' + attachment.mediaType() + ' ' + new String(attachment.content(), java.nio.charset.StandardCharsets.UTF_8).strip();

            return Resource.seeOther("/file");
        }
    }

    /** The file arrives and the download that ends the story is no JSON; the golden is what is missing here. */
    @Test
    void theFileOfARowIsSentAndADownloadCanBeTheEnd() {
        var registry = new ResourceRegistry();
        registry.register(Start.class, Start::new);
        registry.register(File.class, File::new);
        var runner = new StoryRunner(registry, ResourceClient.Options.of((value, type, parameter) -> value));
        var story = new Story("No golden", "app://self/start#link=self:doAttach", 200, "/file", Map.of(), Map.of("attachment", "tests/fixtures/note.txt"), null, null, null, null, false);

        assertThatThrownBy(() -> runner.run(story, "/kata/golden")).isInstanceOf(AssertionError.class).hasMessageContaining("No /kata/golden/no-golden");
        assertThat(received).isEqualTo("note.txt text/plain hello");
    }
}
