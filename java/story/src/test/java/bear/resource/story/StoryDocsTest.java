package bear.resource.story;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bear.resource.Resource;
import bear.resource.ResourceRegistry;
import bear.resource.ResourceUri;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The docs of a small application: a list of memos and the form that adds one. */
class StoryDocsTest {
    private static final String ROWS = """
            [{"name": "Docs: a memo is written", "uri": "app://self/memos#link=self:doWrite?text=Milk", "code": 200, "path": "/memos",
              "body": {"memos.0.text": "Milk"}, "description": "It comes first.", "actor": 1, "flow": ["flow-write"],
              "screen": ["Memos\\nMemos of Hanako"]},
             {"name": "Docs: an empty memo is refused", "uri": "app://self/memos#link=self:doWrite?text=", "code": 400, "path": "/memos",
              "body": {}, "flow": ["flow-write"], "apiOnly": false},
             {"name": "Docs: nobody ran this", "uri": "app://self/memos", "code": 200, "path": "/memos", "body": {}, "flow": [], "apiOnly": true}]""";
    private static final String RULES = """
            - Actor 1: Hanako
            - As a user, I want to write a memo, so that I do not forget.
              - Flow: flow-write
              - Rule: A new memo comes first.
                - Story: Docs: a memo is written
              - Rule: A memo has at most 50 characters.
              - Rule: A memo is not empty.
                - Test: bear.resource.story.StoryDocsTest#everyRuleLeadsToWhatChecksIt
            """;
    private static final String ALPS = """
            {"alps": {"descriptor": [{"id": "Memos", "title": "My memos"}, {"id": "goMemos", "type": "safe", "rt": "#Memos"},
              {"id": "doWrite", "type": "unsafe", "rt": "#Memos", "title": "Write"}, {"id": "doDelete", "type": "idempotent", "rt": "#Memos"}]}}""";

    private static final String HEADER = "<header><a href=\"/\">Notebook</a></header>";

    @TempDir
    private Path dir;

    @BeforeEach
    void write() throws IOException {
        StoryOutput.STARTED.clear();
        Files.deleteIfExists(StoryOutput.DIR.resolve(StoryOutput.CONTRACT));
        Files.writeString(dir.resolve("stories.json"), ROWS);
        Files.writeString(dir.resolve("stories.md"), RULES);
        Files.writeString(dir.resolve("alps.json"), ALPS);
    }

    @Test
    void everyRuleLeadsToWhatChecksIt() throws IOException {
        run("Milk");
        docs();

        assertThat(doc("rules")).contains("**Rules nothing checks** (1)\n\n- [A memo has at most 50 characters.](#a-memo-has-at-most-50-characters)")
                .contains("### A new memo comes first.\n\n| Story | Where it ends |\n| --- | --- |\n| [Docs: a memo is written](docs-a-memo-is-written.md)")
                .contains("**Stories under no rule** (2)")
                .contains("- Test: `bear.resource.story.StoryDocsTest#everyRuleLeadsToWhatChecksIt`");
        assertThat(doc("index")).contains("- Not run: 1\n    - [Docs: nobody ran this]").contains("- `doDelete`").doesNotContain("- `doWrite`");
    }

    /** Beside the transitions no story follows, with the reason or without one. */
    @Test
    void whatIsNotAsTheDesignSaysIsBesideWhatIsNotFollowed() throws IOException {
        docs();
        assertThat(doc("index")).doesNotContain("Design");

        var registry = new ResourceRegistry();
        registry.register(Memos.class, Memos::new);
        var contract = new AlpsContract(registry, "contract/alps.json", "contract/json_schema/").except("app://self/memos answers GET, and is no state", "An example");
        assertThatThrownBy(contract::verify).isInstanceOf(AssertionError.class);
        docs();
        assertThat(doc("index")).contains("- [**Not as the design says**](#differences): 4\n").contains("## Not as the Design Says (4)\n")
                .contains("- app://self/memos answers GET, and is no state<br>Meant: An example\n")
                .contains("- Booking is a state, and no @Link leads to its resource<br>**not settled**\n");
    }

    @ResourceUri("app://self/memos")
    static class Memos {
        Resource<Void> onGet() {
            return Resource.empty();
        }
    }

    @Test
    void aStoryTellsWhatWasDoneAndSeen() throws IOException {
        run("Milk");
        docs();

        assertThat(doc("docs-a-memo-is-written"))
                .contains("- [A new memo comes first.](rules.md#a-new-memo-comes-first)")
                .contains("1. **Add** `doWrite`\n    - Text: Milk\n")
                .contains("| memos.0.text | Milk |  |")
                .contains("> The values were not compared")
                .contains("On the screen:\n\n- Memos<br>Memos of Hanako\n")
                .contains("Signed in as: Hanako")
                .contains("<b>Memos of Hanako</b> <code>Memos</code>")
                .contains("```text\nMemos (/memos?sort=new)\nMemos of Hanako\nMilk\nText []\nAdd\n```");
        assertThat(Files.readString(dir.resolve("out/docs-a-memo-is-written.html")))
                .contains("<a href=\"rules.html#a-new-memo-comes-first\">").contains("--data-urlencode 'text=Milk'").doesNotContain("t0ken");
    }

    @Test
    void theSameRunGivesTheSameTextAndAChangeIsWhereItShows() throws IOException {
        run("Milk");
        docs();
        var index = doc("index");
        var written = doc("docs-a-memo-is-written");
        var refused = doc("docs-an-empty-memo-is-refused");

        run("Milk");
        docs();
        assertThat(doc("docs-a-memo-is-written")).isEqualTo(written);

        run("MILK");
        docs();
        assertThat(doc("docs-a-memo-is-written")).isEqualTo(written.replace("\nMilk\n", "\nMILK\n"));
        assertThat(doc("docs-an-empty-memo-is-refused")).isEqualTo(refused);
        assertThat(doc("index")).isEqualTo(index);
    }

    @Test
    void aFieldThatWasLeftEmptyIsToldToo() throws IOException {
        run("Milk");
        docs();

        assertThat(doc("docs-an-empty-memo-is-refused")).contains("1. **Add** `doWrite`\n    - Text: (empty)\n");
    }

    @Test
    void aFailureIsNotHidden() throws IOException {
        assertThatThrownBy(() -> run(null)).isInstanceOf(AssertionError.class);
        docs();

        assertThat(doc("index")).contains("- Failed: 1\n    - [Docs: a memo is written]");
        assertThat(doc("rules")).contains("[Docs: a memo is written](docs-a-memo-is-written.md) **failed**");
        assertThat(doc("docs-a-memo-is-written")).contains("> **This story failed.**");
    }

    @Test
    void aRuleThatNamesNothingStopsTheDocsAndOtherFilesStay() throws IOException {
        Files.createDirectories(dir.resolve("out"));
        Files.writeString(dir.resolve("out/mine.md"), "mine");
        Files.writeString(dir.resolve("stories.md"), RULES.replace("Story: Docs: a memo is written", "Story: gone"));
        assertThatThrownBy(this::docs).hasMessageContaining("A new memo comes first. Story: gone");

        Files.writeString(dir.resolve("stories.md"), RULES);
        docs();
        assertThat(dir.resolve("out/mine.md")).exists();
    }

    /** A row of an application without an API has no body: the rules tell what the screen says. */
    @Test
    void theEndOfAStoryWithoutABodyIsItsScreen() throws IOException {
        Files.writeString(dir.resolve("stories.json"), ROWS.replace("\"body\": {\"memos.0.text\": \"Milk\"},", ""));
        run("Milk");
        // And they are found beside the rules, without an option
        StoryDocs.main("--rules=" + dir.resolve("stories.md"), "--alps=" + dir.resolve("alps.json"), "--out=" + dir.resolve("out"), "--node=");

        assertThat(doc("rules")).contains("It comes first. | `200` Memos<br>Memos of Hanako |");
        assertThat(doc("docs-a-memo-is-written")).doesNotContain("were not compared");
    }

    /** Who sees what on every page is told once, and a page tells only what is another there. */
    @Test
    void whatIsOnEveryPageIsToldOnce() throws IOException {
        run("Milk");
        docs();

        assertThat(doc("index")).contains("## Words on Every Page\n").contains("**Hanako**\n\n```text\nNotebook (/)\n```\n\n**Nobody signed in**\n\n```text\nNotebook (/)\n```\n");
        assertThat(doc("docs-a-memo-is-written")).doesNotContain("Notebook").contains("[Words on every page](index.md#everywhere)");

        // Three of the four pages Hanako sees have it
        Files.writeString(dir.resolve("stories.json"), ROWS.replace("\"code\": 400", "\"actor\": 1, \"code\": 400"));
        run("Milk", "<header>Closed</header>");
        docs();
        assertThat(doc("docs-a-memo-is-written")).contains("```text\nClosed\nMemos (/memos?sort=new)\n");

        run("Milk", "");
        docs();
        assertThat(doc("docs-a-memo-is-written")).containsOnlyOnce("> Not here, though on every page: Notebook (/)\n");
    }

    @Test
    void theWordsTellWhatCanBeChosen() {
        assertThat(ScreenWords.of("""
                <label><input type="radio" value="9">09:00</label><label><input type="radio" value="10" disabled>10:00</label>
                <label><input type="checkbox" value="1" checked>All</label>""")).isEqualTo("[ ] 09:00\n[-] 10:00\n[*] All");
    }

    @Test
    void aChoiceIsNamedByItsLegend() {
        var log = """
                curl -s -i 'http://localhost:8080/slots'

                HTTP/1.1 200
                Content-Type: text/html

                <form class="goAsk"><fieldset><legend>Time</legend><label><input type="radio" name="time" value="9"><span>09:00</span></label></fieldset>
                <input type="radio" name="kind" value="a"><button>Next</button></form>
                """;
        var story = Story.of("[{\"name\": \"s\", \"uri\": \"app://self/slots#link=self:goAsk?time=9&kind=a\", \"code\": 200, \"path\": \"/ask\"}]").getFirst();

        assertThat(StoryReport.of(story, List.of(), "", false, "", "", log, Map.of()).steps().getFirst().inputs()).containsOnly(Map.entry("Time", "9"), Map.entry("kind", "a"));
    }

    private void docs() {
        StoryDocs.main("--stories=" + dir.resolve("stories.json"), "--rules=" + dir.resolve("stories.md"), "--alps=" + dir.resolve("alps.json"),
                "--golden=" + dir, "--out=" + dir.resolve("out"), "--node=");
    }

    private String doc(String name) throws IOException {
        return Files.readString(dir.resolve("out").resolve(name + ".md"));
    }

    /** @param shown the memo the page shows, or null to answer the first memo with an error */
    private void run(String shown) throws IOException {
        run(shown, HEADER);
    }

    /** @param header of the pages that have a memo */
    private void run(String shown, String header) throws IOException {
        var memos = new String[] {""};
        var server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/memos", exchange -> {
            var body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            var posts = exchange.getRequestMethod().equals("POST");
            var empty = body.endsWith("text=");
            if (posts && !empty && shown != null) {
                memos[0] = "<p>" + shown + "</p>";
                exchange.getResponseHeaders().add("Location", "/memos");
            }

            var page = """
                    %s<main><nav><a class="goMemos" href="/memos?sort=new">Memos</a></nav><h1>Memos of Hanako</h1>%s
                    <form class="doWrite" method="post" action="/memos"><input type="hidden" name="_csrf" value="t0ken%d"/>
                    <label>Text <input name="text"></label><button>Add</button></form>""".formatted(posts || memos[0].isEmpty() ? HEADER : header, posts ? "" : memos[0], System.nanoTime()).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "text/html");
            exchange.sendResponseHeaders(posts ? empty ? 400 : shown == null ? 500 : 303 : 200, page.length);
            exchange.getResponseBody().write(page);
            exchange.close();
        });
        server.start();
        try {
            for (var story : Story.of(ROWS).subList(0, 2)) {
                memos[0] = "";
                new HttpStoryRunner(URI.create("http://localhost:" + server.getAddress().getPort()), Map.of("Accept", "text/html")).run(story);
            }
        } finally {
            server.stop(0);
        }
    }
}
