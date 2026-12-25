package bear.resource.story;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bear.resource.Download;
import bear.resource.Link;
import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import bear.resource.UploadedFile;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Map;
import java.util.Set;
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

    @ResourceUri("app://self/guest")
    static class Guest {
        Resource<Void> onGet(String partnerPhone) {
            return Resource.empty();
        }
    }

    /** The tree that is left for the reader to accept is one to commit. */
    @Test
    void whatIsHiddenIsNotInTheTree() throws IOException {
        var story = new Story("A secret", "app://self/guest?partnerPhone=0123", 200, "/guest", Map.of(), null, null, null, null, null, false, null);
        var runner = new StoryRunner(ResourceClient.of(new Guest()), Set.of("phone"));

        assertThatThrownBy(() -> runner.run(story, "/kata/golden")).hasMessageContaining("[FILTERED]").message().doesNotContain("0123");
        assertThat(Files.readString(StoryOutput.DIR.resolve(StoryOutput.RECEIVED).resolve(story.slug() + ".stree.txt")))
                .contains("params.partnerPhone: [FILTERED]", "replayable: false").doesNotContain("0123");
    }

    @ResourceUri("app://self/host")
    static class Host {
        Resource<Map<String, Object>> onGet() {
            return Resource.ok(Map.of("home", Map.of("phone", "0123", "token", "s3cret")));
        }
    }

    @Test
    void norIsItInTheReasonOfAFailure() {
        var runner = new StoryRunner(ResourceClient.of(new Host()), Set.of("phone"));
        for (var key : new String[] {"home", "home.phone", "home.token"}) {
            var story = new Story("A secret", "app://self/host", 200, "/host", Map.of(key, 1), null, null, null, null, null, false, null);

            assertThatThrownBy(() -> runner.run(story, "/kata/golden")).isInstanceOf(AssertionError.class)
                    .hasMessageContaining(key).hasMessageNotContainingAny("0123", "s3cret");
        }
    }

    /** The file arrives and the download that ends the story is no JSON; the golden is what is missing here. */
    @Test
    void theFileOfARowIsSentAndADownloadCanBeTheEnd() {
        var runner = new StoryRunner(ResourceClient.of(new Start(), new File()));
        var story = new Story("No golden", "app://self/start#link=self:doAttach", 200, "/file", Map.of(), Map.of("attachment", "tests/fixtures/note.txt"), null, null, null, null, false, null);

        assertThatThrownBy(() -> runner.run(story, "/kata/golden")).isInstanceOf(AssertionError.class).hasMessageContaining("No /kata/golden/no-golden");
        assertThat(received).isEqualTo("note.txt text/plain hello");
    }
}
