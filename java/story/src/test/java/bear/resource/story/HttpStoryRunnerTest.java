package bear.resource.story;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bear.resource.Link;
import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import bear.resource.UploadedFile;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HttpStoryRunnerTest {
    private final List<String> requests = new ArrayList<>();
    private HttpServer server;
    private String away = "";
    private HttpStoryRunner user;

    @BeforeEach
    void serve() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", exchange -> {
            var body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            requests.add((exchange.getRequestMethod() + " " + exchange.getRequestURI() + " " + body).strip());
            switch (exchange.getRequestURI().getPath()) {
                case "/page" -> {
                    exchange.getResponseHeaders().add("Set-Cookie", "session=s1; Path=/");
                    answer(exchange, 200, "text/html;charset=UTF-8", """
                            <a class="other goItem" href="/item?id=1&amp;tab=a#top">first</a><a class="goItem" href="/item?id=2">second</a>
                            <form method="post" action="/save?from=page" class="doSave">
                              <input type="hidden" name="_csrf" value="token"><input type="hidden" name="id" value="1">
                              <input name="title" value="typed"><input type="hidden" name="off" value="x" disabled>
                              <button type="button" name="b" value="no">-</button>
                              <button name="act" value="save">Save</button><button name="act" value="drop">Drop</button>
                            </form>""");
                }
                case "/search" -> answer(exchange, 200, "text/html;charset=UTF-8", """
                        <form method="get" action="/search" class="goSearch">
                          <input type="date" name="day" value="2026-01-20"><input name="empty"><input type="file" name="file">
                          <select name="kind"><option value="">all</option><option value="tent" selected>Tents</option></select>
                          <select name="none"><option value="">all</option></select><textarea name="note">two
                        lines</textarea>
                          <input type="checkbox" name="free" value="true" checked><input type="checkbox" name="off" value="true">
                          <button name="go" value="1">Go</button>
                        </form>""");
                case "/hal" -> answer(exchange, 200, "application/hal+json", """
                        {"id": 1, "_links": {"goItem": {"href": "/item{?id}", "templated": true}, "doSave": {"href": "/save?id=1", "method": "put"}}}""");
                case "/save" -> {
                    var signedIn = "session=s1".equals(exchange.getRequestHeaders().getFirst("Cookie"));
                    exchange.getResponseHeaders().add("Location", "/item?id=1&cookie=" + signedIn);
                    answer(exchange, 303, "text/html", "");
                }
                case "/item" -> answer(exchange, 200, "application/hal+json", "{\"item\": {\"done\": true, \"note\": null}, \"_links\": {}}");
                case "/loop" -> {
                    exchange.getResponseHeaders().add("Location", "/loop");
                    answer(exchange, 303, "text/html", "");
                }
                case "/redirect" -> {
                    exchange.getResponseHeaders().add("Location", "http://localhost:" + server.getAddress().getPort() + "/home");
                    answer(exchange, 302, "text/html", "");
                }
                case "/home" -> {
                    exchange.getResponseHeaders().add("Location", "/notes/new");
                    answer(exchange, 302, "text/html", "");
                }
                case "/notes" -> answer(exchange, 200, "text/html;charset=UTF-8", """
                        <h1>Notes</h1><ul>
                        <li><a class="goNote" href="/notes/7">Milk</a> <form class="doDelete" method="post" action="/notes/7/delete"><button>Delete</button></form></li>
                        <li><a class="goNote" href="/notes/8">Bread</a> <form class="doDelete" method="post" action="/notes/8/delete"><button>Delete</button></form></li>
                        </ul><a href="?page=2">Older</a>""");
                case "/notes/7" -> answer(exchange, 200, "text/html", "<form class=\"doDelete\" method=\"post\" action=\"/notes/7/delete\"><button>Delete</button></form>");
                case "/notes/new" -> answer(exchange, 200, "text/html;charset=UTF-8", """
                        <form class="doWrite" method="post"><input name="text"><button>Add</button></form>
                        <a class="goHelp" href="help">?</a><a class="goLonger" href="?rows=9">+</a>""");
                case "/guest" -> answer(exchange, 200, "application/hal+json", """
                        {"name": "Ann", "home": {"phone_number": "0123"}, "_links": {
                          "doChangePhone": {"href": "/guest?id=1&phone=0123", "method": "put"}, "goGuest": {"href": "/guest?id=1"}, "goNone": {"href": "/none"},
                          "doKnock": {"href": "/refused", "method": "post"}, "goRefused": {"href": "/refused"}, "goItem": {"href": "/item"}}}""");
                case "/guest-page" -> answer(exchange, 200, "text/html;charset=UTF-8", """
                        <a class="goGuest" href="/guest?id=1&amp;phone=0123&amp;tab=a">Ann</a><form class="doSave" method="post" action="/save?phone=0123">
                        <input value="0123" name="guests[0][phone]"><textarea name="phoneNote">0123</textarea>
                        <select name="phoneKind"><option selected>home</option></select><input name="city" value="Kobe"></form>""");
                case "/tries" -> answer(exchange, 200, "text/html;charset=UTF-8", """
                        <form class="do500" method="post" action="/fail/500"></form><form class="do404" method="post" action="/fail/404"></form>
                        <form class="do405" method="post" action="/fail/405"></form><form class="do409" method="post" action="/fail/409"></form>
                        <a class="goItem" href="/item">next</a>""");
                case "/fail/500", "/fail/404", "/fail/405", "/fail/409" -> answer(
                        exchange, Integer.parseInt(exchange.getRequestURI().getPath().substring(6)), "text/html", "No");
                case "/signed" -> {
                    exchange.getResponseHeaders().add("X-Auth-Token", "s3cret");
                    exchange.getResponseHeaders().add("X-Phone", "0123");
                    answer(exchange, 200, "text/html", """
                            <meta name="_csrf" content="s3cret"/><meta content='s3cret' name='csrf-token'><meta name="viewport" content="wide">
                            <form class="doSave" method="post" action="/save"><input type="hidden" value="s3cret" name="_csrf"><input name='token' value='s3cret'>
                            <input name=password value=s3cret><input value='0123' name='phone'><input value="a > b" name="title"></form>
                            <a class="goItem" href="/item?token=s3cret&amp;tab=a">x</a>""");
                }
                case "/session" -> answer(exchange, 200, "application/hal+json", """
                        {"author": "Ann", "keyword": "tent", "accessToken": "s3cret", "users": [{"password": "s3cret", "phone": "0123"}],
                         "_links": {"goItem": {"href": "/item?token=s3cret&tab=a"}}}""");
                case "/away" -> answer(exchange, 200, "text/html",
                        "<a class=\"goAway\" href=\"" + away + "/there?id=1\">x</a><a class=\"goHome\" href=\"http://" + exchange.getRequestHeaders().getFirst("Host") + "/item\">x</a>");
                case "/lost" -> {
                    exchange.getResponseHeaders().add("Location", "https://example.com/?token=s3cret&phone=0123");
                    answer(exchange, 303, "text/html", "");
                }
                case "/refused" -> answer(exchange, 403, "application/hal+json", "{\"message\": \"No\"}");
                case "/api/hal" -> answer(exchange, 200, "application/hal+json", "{\"_links\": {\"goItem\": {\"href\": \"/api/item\"}}}");
                case "/api/item" -> answer(exchange, 200, "application/hal+json", "{}");
                default -> answer(exchange, 404, "text/html", "<a class=\"goItem\" href=\"/item\">x</a>");
            }
        });
        server.start();
        user = new HttpStoryRunner(URI.create("http://localhost:" + server.getAddress().getPort()), Map.of());
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private static void answer(HttpExchange exchange, int code, String type, String body) throws IOException {
        exchange.getResponseHeaders().add("Content-Type", type);
        var bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(code, bytes.length == 0 ? -1 : bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    @Test
    void theApplicationMayBeBelowAPath() {
        var client = new HttpStoryRunner(URI.create("http://localhost:" + server.getAddress().getPort() + "/api"), Map.of());

        assertThat(client.follow("app://self/hal#link=self:goItem").path()).isEqualTo("/item");
        assertThat(client.send("GET", "/item", Map.of()).code()).isEqualTo(200);
        assertThat(requests).containsExactly("GET /api/hal", "GET /api/item", "GET /api/item");
    }

    @Test
    void theFirstElementWithTheRelIsFollowedWithoutItsFragment() {
        user.follow("app://self/page#link=self:goItem?id=3");

        assertThat(requests).containsExactly("GET /page", "GET /item?id=3&tab=a");
    }

    @Test
    void aFormSendsItsHiddenFieldsAndDefaultButtonAndTheCookieAndThenTheLocationIsRead() {
        user.follow("app://self/page#link=self:doSave?title=a+b&id=9");

        assertThat(requests).containsExactly(
                "GET /page", "POST /save _csrf=token&id=9&title=a+b&act=save&from=page", "GET /item?id=1&cookie=true");
    }

    /** As a browser does with what the page has filled in and the user leaves as it is. */
    @Test
    void aFormSendsTheValuesItIsFilledInWith() {
        user.follow("app://self/search#link=self:goSearch?page=2");

        assertThat(requests).containsExactly("GET /search", "GET /search?day=2026-01-20&kind=tent&note=two%0Alines&free=true&go=1&page=2");
    }

    @Test
    void aHalLinkGivesTheMethodAndItsTemplateIsFilledByTheStory() {
        user.follow("app://self/hal#link=self:goItem?id=7");
        user.follow("app://self/hal#link=self:doSave?title=x");

        assertThat(requests).containsExactly(
                "GET /hal", "GET /item?id=7", "GET /hal", "PUT /save id=1&title=x", "GET /item?id=1&cookie=false");
    }

    /** What the user looks at beside the page, as a client of the application has it. */
    @Test
    void aNewLinkIsAddedToTheStateAndTheWayGoesOnFromThere() {
        var end = user.follow("app://self/guest#link=new:goItem?id=3,new:goNone");

        assertThat(end.path()).isEqualTo("/guest");
        BodyAssert.assertBody(end.view(), Map.of("name", "Ann", "goItem.item.done", true));
        assertThat(end.view()).as("what is not there").contains("\"goNone\":null");
        assertThat(user.follow("app://self/guest#link=new:goItem,self:goGuest").path()).isEqualTo("/guest");
        assertThat(user.follow("app://self/guest#link=new:goRefused,self:goGuest").code()).as("any other refusal is the answer").isEqualTo(403);
        BodyAssert.assertBody(user.follow("app://self/guest#link=new:doKnock,new:doKnock").view(), Map.of("name", "Ann", "doKnock.message", "No"));
        assertThat(user.follow("app://self/page#link=new:goItem,self:doSave").path()).as("a page stays as it is").isEqualTo("/item");
    }

    /** A refusal is what the user is told; that the application is broken, or has no such thing, must not pass unseen. */
    @Test
    void aWriteThatFailsBehindANewLinkEndsTheWay() {
        for (var code : List.of(500, 404, 405)) {
            var end = user.follow("app://self/tries#link=new:do" + code + ",self:goItem");

            assertThat(end.code()).isEqualTo(code);
            assertThat(end.path()).isEqualTo("/fail/" + code);
        }

        assertThat(user.follow("app://self/tries#link=new:do409,self:goItem").path()).isEqualTo("/item");
    }

    @ResourceUri("app://self/tries")
    static class Tries {
        @Link(rel = "doTry", href = "app://self/try", method = Method.POST)
        @Link(rel = "goNext", href = "app://self/next")
        Resource<Map<String, Integer>> onGet() {
            return Resource.ok(Map.of("id", 1));
        }
    }

    @ResourceUri("app://self/try")
    static class Try {
        Resource<Void> onPost(int code) {
            return Resource.refused(code, Map.of("message", "No"));
        }
    }

    @ResourceUri("app://self/next")
    static class Next {
        Resource<Map<String, Integer>> onGet() {
            return Resource.ok(Map.of("id", 2));
        }
    }

    /** One story must not end in two places. */
    @Test
    void aStoryEndsInTheSamePlaceOverHttpAndWithoutIt() {
        var client = ResourceClient.of(new Tries(), new Try(), new Next()).followingWrites();
        server.createContext("/tries-hal", exchange -> answer(exchange, 200, "application/hal+json", """
                {"id": 1, "_links": {"doTry": {"href": "/try", "method": "post"}, "goNext": {"href": "/next"}}}"""));
        server.createContext("/try", exchange -> {
            var body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            answer(exchange, Integer.parseInt(body.replace("code=", "")), "application/hal+json", "{\"message\": \"No\"}");
        });
        server.createContext("/next", exchange -> answer(exchange, 200, "application/hal+json", "{\"id\": 2}"));

        for (var code : List.of(400, 401, 403, 404, 405, 409, 410, 422, 429, 500, 503)) {
            var way = "#link=new:doTry?code=" + code + ",self:goNext";
            var overHttp = user.follow("app://self/tries-hal" + way);
            var without = client.get("app://self/tries" + way);

            assertThat(without.code() + " " + without.uri().path()).as("after " + code).isEqualTo(overHttp.code() + " " + overHttp.path());
        }
    }

    @Test
    void whatIsHiddenIsNotInTheLog() throws IOException {
        var hiding = new HttpStoryRunner(URI.create("http://localhost:" + server.getAddress().getPort()), Map.of(), "/kata", Set.of("phone"));

        for (var uri : List.of("app://self/guest?partnerPhone=0123", "app://self/guest-page?phone=0123#link=self:doSave?guests[0][phone]=0123")) {
            var story = new Story("hidden", uri, 200, uri.contains("page") ? "/item" : "/guest", Map.of(), null, null, null, null, null, false, null);
            hiding.run(story);

            var log = Files.readString(StoryOutput.DIR.resolve("http").resolve("hidden.log"));
            assertThat(log).doesNotContain("0123").contains("***");
            assertThat(HttpLog.read(log)).isNotEmpty();
        }

        var log = Files.readString(StoryOutput.DIR.resolve("http").resolve("hidden.log"));
        assertThat(log).contains("'guests[0][phone]=***'", "value=\"Kobe\"", "tab=a", "<option>home").doesNotContain("selected");
        assertThat(requests).as("they are sent").contains("GET /guest?partnerPhone=0123");
    }

    /** The rels, the attributes in any order, and what a program reads instead of a user. */
    @Test
    void whatIsSecretIsInNoRecord() throws IOException {
        var hiding = new HttpStoryRunner(base(), Map.of("Authorization", "Bearer s3cret"), "/kata", Set.of("phone"));
        var logs = new ArrayList<String>();
        for (var path : List.of("/signed", "/session")) {
            hiding.run(new Story("secret", "app://self" + path, 200, path, Map.of(), null, null, null, null, null, false, null));
            logs.add(Files.readString(StoryOutput.DIR.resolve("http").resolve("secret.log")));
        }

        assertThat(logs).allSatisfy(log -> assertThat(log).doesNotContain("s3cret", "0123"));
        assertThat(logs.get(0)).contains("content=\"wide\"", "value=\"a > b\"", "tab=a");
        assertThat(logs.get(1)).contains("\"author\" : \"Ann\"", "\"keyword\" : \"tent\"", "tab=a");
    }

    /** A failed story is written down with the reason. */
    @Test
    void norIsItInTheReasonOfAFailure() {
        var hiding = new HttpStoryRunner(base(), Map.of(), "/kata", Set.of("phone"));

        for (var uri : List.of("app://self/signed#link=self:goNone", "app://self/session#link=self:goNone", "app://self/lost")) {
            assertThatThrownBy(() -> hiding.follow(uri)).isInstanceOf(AssertionError.class)
                    .hasMessageContaining("***").hasMessageNotContainingAny("s3cret", "0123");
        }

        for (var key : List.of("users.0.phone", "users.0.none", "users.5", "users.0.password.x", "none")) {
            var story = new Story("secret", "app://self/session", 200, "/session", Map.of(key, 1), null, null, null, null, null, false, null);
            assertThatThrownBy(() -> hiding.run(story)).isInstanceOf(AssertionError.class)
                    .hasMessageContaining(key).hasMessageNotContainingAny("s3cret", "0123");
        }
    }

    /** A link may lead anywhere; the headers are for the application. */
    @Test
    void theHeadersOfTheUserDoNotGoToAnotherServer() throws IOException {
        var headers = new ArrayList<String>();
        var other = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        for (var each : List.of(server, other)) {
            each.createContext(each == server ? "/item" : "/there", exchange -> {
                headers.add(exchange.getRequestURI() + " " + exchange.getRequestHeaders().getFirst("X-Key"));
                answer(exchange, 200, "text/html", "x");
            });
        }

        other.start();
        try {
            away = "http://localhost:" + other.getAddress().getPort();
            var signedIn = new HttpStoryRunner(base(), Map.of("X-Key", "s3cret", "Cookie", "id=s3cret"));
            signedIn.run(new Story("away", "app://self/away#link=self:goAway", 200, away + "/there", Map.of(), null, null, null, null, null, false, null));
            signedIn.follow("app://self/away#link=self:goHome");
        } finally {
            other.stop(0);
        }

        assertThat(headers).containsExactly("/there?id=1 null", "/item s3cret");
        assertThat(HttpLog.read(Files.readString(StoryOutput.DIR.resolve("http").resolve("away.log")))).last()
                .satisfies(exchange -> assertThat(exchange.uri()).hasPath("/there").hasQuery("id=1"));
    }

    private URI base() {
        return URI.create("http://localhost:" + server.getAddress().getPort());
    }

    @Test
    void anErrorEndsTheWay() {
        assertThat(user.follow("app://self/none#link=self:goItem").code()).isEqualTo(404);
        assertThat(requests).containsExactly("GET /none");
    }

    @Test
    void aLinkThatIsNotOfferedAndALoopFail() {
        assertThatThrownBy(() -> user.follow("app://self/page#link=self:doDelete")).isInstanceOf(AssertionError.class).hasMessageContaining("rel:doDelete");
        assertThatThrownBy(() -> user.follow("app://self/loop")).isInstanceOf(AssertionError.class).hasMessageContaining("redirects again");
    }

    /** What Spring answers for "redirect:/home", and what a browser does with it. */
    @Test
    void aFoundIsReadAsASeeOtherAndMayLeadToAnother() {
        assertThat(user.follow("app://self/redirect").path()).isEqualTo("/notes/new");
        assertThat(requests).containsExactly("GET /redirect", "GET /home", "GET /notes/new");
    }

    /** Where the path names the row, and not the query, the value of the story tells which row it is. */
    @Test
    void theRowIsTheOneWhosePathHasTheValueOfTheStory() {
        user.follow("app://self/notes#link=self:goNote?noteId=8");
        user.follow("app://self/notes#link=self:doDelete?noteId=8");

        assertThat(requests).containsExactly("GET /notes", "GET /notes/8", "GET /notes", "POST /notes/8/delete");
    }

    @Test
    void aRowThatIsNotThereIsNotTheFirstOne() {
        assertThatThrownBy(() -> user.follow("app://self/notes#link=self:doDelete?noteId=9")).isInstanceOf(AssertionError.class)
                .hasMessageContaining("rel:doDelete").hasMessageContaining("noteId=9");
        assertThatThrownBy(() -> user.follow("app://self/notes/7#link=self:doDelete?noteId=9")).as("the only one").isInstanceOf(AssertionError.class);
        assertThat(requests).containsExactly("GET /notes", "GET /notes/7");
    }

    @Test
    void anAddressIsReadFromWhereThePageIs() {
        user.follow("app://self/notes/new?rows=5#link=self:doWrite?text=Milk");
        user.follow("app://self/notes/new#link=self:goLonger");
        user.follow("app://self/notes/new#link=self:goHelp");

        assertThat(requests).containsExactly("GET /notes/new?rows=5", "POST /notes/new rows=5&text=Milk",
                "GET /notes/new", "GET /notes/new?rows=9", "GET /notes/new", "GET /notes/help");
    }

    @Test
    void theWordsOnTheLastScreenAreComparedWithTheStory() {
        user.run(screen("Notes", "Milk\nDelete\nBread"));
        user.run(screen("Older", "Delete\nOlder (/notes?page=2)"));

        assertThatThrownBy(() -> user.run(screen("Mil"))).as("a part of a line").isInstanceOf(AssertionError.class).hasMessageContaining("screen");
        assertThatThrownBy(() -> user.run(screen("Older (/notes?page=3)"))).isInstanceOf(AssertionError.class).hasMessageContaining("screen");
    }

    @Test
    void theEndIsComparedWithTheStory() {
        user.run(story(Map.of("item.done", true)));

        assertThatThrownBy(() -> user.run(story(Map.of("item.done", false)))).isInstanceOf(AssertionError.class).hasMessageContaining("item.done");
    }

    @Test
    void theFilesGoWithTheFirstPostOnly() {
        var end = user.follow("app://self/page#link=self:doSave?title=a", Map.of("attachment", new UploadedFile("領収書\"1.pdf", "application/pdf", new byte[] {1, 2})));

        assertThat(end.path()).isEqualTo("/item");
        assertThat(requests).hasSize(3);
        assertThat(requests.get(1)).startsWith("POST /save --story-")
                .contains("name=\"_csrf\"\r\n\r\ntoken\r\n", "name=\"attachment\"; filename=\"領収書%221.pdf\"\r\nContent-Type: application/pdf\r\n\r\n\u0001\u0002\r\n--story-");
    }

    @Test
    void theFileOfARowIsReadFromTheFixtures() {
        user.run(new Story("s", "app://self/page#link=self:doSave", 200, "/item", Map.of(), Map.of("attachment", "tests/fixtures/note.txt"), null, null, null, null, false, null));

        assertThat(requests.get(1)).contains("filename=\"note.txt\"\r\nContent-Type: text/plain\r\n\r\nhello");
    }

    @Test
    void aBodyThatIsNotJsonIsNotCompared() {
        assertThat(user.run(new Story("s", "app://self/page", 200, "/page", Map.of("x", 1), null, null, null, null, null, false, null)).isJson()).isFalse();
    }

    @Test
    void aFileWithAJapaneseNameIsReadInAnyLocale() throws Exception {
        // Made by a process, which passes the bytes of the name on
        var target = Path.of(Fixtures.class.getResource("/kata/fixtures").toURI());
        var script = "printf '%s' golden > \"$1/$(printf '\\346\\211\\277\\350\\252\\215').txt\"";
        assertThat(new ProcessBuilder("sh", "-c", script, "sh", target.toString()).start().waitFor()).isZero();

        assertThat(Fixtures.read("/kata/fixtures/承認.txt")).asString().isEqualTo("golden");
    }

    private static Story story(Map<String, Object> body) {
        return new Story("A story", "app://self/hal#link=self:goItem?id=1", 200, "/item", body, null, null, null, null, null, false, null);
    }

    private static Story screen(String... words) {
        return new Story("s", "app://self/notes", 200, "/notes", Map.of(), null, null, null, null, null, false, List.of(words));
    }
}
