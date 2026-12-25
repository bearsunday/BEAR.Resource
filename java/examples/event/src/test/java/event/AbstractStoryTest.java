package event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bear.resource.Download;
import bear.resource.InputError;
import bear.resource.Method;
import bear.resource.ResourceClient;
import bear.resource.ResourceException;
import bear.resource.Response;
import bear.resource.story.Story;
import event.domain.SampleData;
import event.security.ApplicationTokens;
import event.security.ApplyLimit;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The stories and their rules, by following the links of the app resources. */
@SpringBootTest(properties = "event.token-key=" + AbstractStoryTest.KEY)
@Import({World.class, ActingOrganizer.class})
abstract class AbstractStoryTest {
    static final String KEY = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";
    static final String OPEN = "1f0c0001-5b7e-4c3a-9d21-6a8e4f2b0001";
    static final String CLOSED = "1f0c0004-5b7e-4c3a-9d21-6a8e4f2b0004";
    static final String DRAFT = "1f0c0005-5b7e-4c3a-9d21-6a8e4f2b0005";
    static final String CANCELLED = "1f0c0006-5b7e-4c3a-9d21-6a8e4f2b0006";
    static final String NAOKOS = "a7d30001-0e5f-4b86-8c12-93b1d7e60001";
    static final Instant OPEN_STARTS = Instant.parse("2026-01-22T05:00:00Z");

    @Autowired
    private ResourceClient application;

    @Autowired
    private SampleData data;

    @Autowired
    private ActingOrganizer.Actor actor;

    @Autowired
    World.MovableClock clock;

    @Autowired
    ApplicationTokens tokens;

    @Autowired
    ApplyLimit limit;

    ResourceClient client;

    static List<Story> stories() {
        return Story.load("/kata/stories.json");
    }

    @BeforeEach
    void startAgain() {
        clock.at(World.START);
        data.reset();
        limit.reset();
        actor.is(null);
        client = application.followingWrites();
    }

    @ParameterizedTest
    @MethodSource("stories")
    void story(Story story) {
        actor.is(story.actor());
        var end = client.get(story.uri());

        assertThat(end.code()).as("code").isEqualTo(story.code());
        assertThat(end.uri().path()).as("path").isEqualTo(story.path());
        story.body().forEach((path, expected) -> assertThat(value(end, path)).as(path).isEqualTo(String.valueOf(expected)));
    }

    /** "events.0.title" and, for how many there are, "events.#". */
    static String value(Response response, String path) {
        JsonNode node = JsonMapper.shared().valueToTree(response.content());
        for (var name : path.split("\\.")) {
            if (name.equals("#")) {
                return String.valueOf(node.size());
            }

            node = name.matches("\\d+") ? node.path(Integer.parseInt(name)) : node.path(name);
        }

        assertThat(node.isMissingNode()).as(path + " is there").isFalse();

        return node.asString();
    }

    Response apply(String eventId, String name, String email) {
        return client.request(Method.POST, "app://self/applications", Map.of("eventId", eventId, "attendeeName", name, "email", email));
    }

    Response applicationOf(String token) {
        return client.request(Method.GET, "app://self/application", Map.of("token", token));
    }

    Response cancel(String token) {
        return client.request(Method.DELETE, "app://self/application-cancel", Map.of("token", token));
    }

    String naokosToken() {
        return tokens.issue(NAOKOS, OPEN, OPEN_STARTS);
    }

    String seats(String eventId) {
        return value(client.get("app://self/event?eventId=" + eventId), "remainingSeats");
    }

    static void refused(Response response, int code, String message) {
        assertThat(response.code()).isEqualTo(code);
        assertThat(value(response, "message")).isEqualTo(message);
    }

    @Test
    void aChangedLinkOpensAndCancelsNothing() {
        var token = naokosToken();
        for (var i = 0; i < token.length(); i += 7) {
            var changed = token.substring(0, i) + (token.charAt(i) == 'A' ? 'B' : 'A') + token.substring(i + 1);
            refused(applicationOf(changed), 404, "このリンクは使えません");
            refused(cancel(changed), 404, "このリンクは使えません");
        }

        refused(applicationOf(NAOKOS), 404, "このリンクは使えません");
        assertThat(value(applicationOf(token), "attendeeName")).isEqualTo("伊藤直子");
    }

    @Test
    void theLinkEndsWhenTheEventStarts() {
        var token = naokosToken();
        clock.at(OPEN_STARTS.minusNanos(1));
        assertThat(applicationOf(token).code()).isEqualTo(200);
        clock.at(OPEN_STARTS);
        refused(applicationOf(token), 410, "イベントが始まったため、このリンクは使えません");
        refused(cancel(token), 410, "イベントが始まったため、このリンクは使えません");
        refused(apply(OPEN, "x", "x@example.net"), 409, "このイベントは申込を受け付けていません（イベントは始まっています）");
        assertThat(seats(OPEN)).isEqualTo("17");
    }

    @Test
    void cancellingTwiceFreesOneSeat() {
        var token = naokosToken();
        assertThat(cancel(token).resource().location()).isEqualTo("/event?eventId=" + OPEN);
        assertThat(cancel(token).code()).isEqualTo(303);
        assertThat(seats(OPEN)).isEqualTo("18");
        refused(applicationOf(token), 410, "この申込は取り消されています");

        actor.is(1);
        var left = client.get("app://self/applicants?eventId=" + OPEN);
        assertThat(value(left, "applicants.#")).isEqualTo("2");
        assertThat(value(left, "applicants.0.attendeeName")).isEqualTo("加藤翔");
    }

    @Test
    void anApplicationToACancelledOrClosedEventCanBeCancelled() {
        actor.is(1);
        client.request(Method.PUT, "app://self/event-cancel", Map.of("eventId", OPEN));
        assertThat(value(applicationOf(naokosToken()), "availability")).isEqualTo("cancelled");
        assertThat(cancel(naokosToken()).code()).isEqualTo(303);
        assertThat(seats(OPEN)).isEqualTo("18");
        var closed = tokens.issue("a7d30008-0e5f-4b86-8c12-93b1d7e60008", CLOSED, Instant.parse("2026-01-29T02:00:00Z"));
        assertThat(cancel(closed).code()).isEqualTo(303);
        assertThat(seats(CLOSED)).isEqualTo("9");
    }

    @Test
    void tenApplicationsAnHourAndNoMore() {
        for (var i = 0; i < 10; i++) {
            assertThat(apply(OPEN, "x", "x" + i + "@example.net").code()).isEqualTo(201);
        }

        refused(apply(OPEN, "x", "x10@example.net"), 429, "申込が続いたため、しばらく受け付けません。時間をおいてから申し込んでください");
        clock.at(World.START.plus(Duration.ofHours(1)));
        assertThat(apply(OPEN, "x", "x10@example.net").code()).isEqualTo(201);
    }

    @Test
    void aDraftIsRefusedLikeAnEventThatIsNotThere() {
        assertThat(client.get("app://self/event?eventId=" + DRAFT).content().toString())
                .isEqualTo(client.get("app://self/event?eventId=none").content().toString().replace("none", DRAFT));
        refused(apply(DRAFT, "x", "x@example.net"), 404, "そのイベントは見つかりません");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/events", "/event?eventId=" + OPEN, "/event?eventId=" + CANCELLED})
    void theOpenResourcesNameNobody(String uri) {
        assertThat(JsonMapper.shared().writeValueAsString(client.get("app://self" + uri).content()))
                .doesNotContain("@example").doesNotContain("伊藤").doesNotContain("林健太");
    }

    @ParameterizedTest
    @CsvSource({
        "GET, organizer-events", "POST, organizer-events", "GET, organizer-event", "PUT, event-edit", "DELETE, event-discard",
        "PUT, event-publish", "PUT, event-close", "PUT, event-cancel", "GET, applicants", "GET, applicants-csv"})
    void withoutASignInNothingOfTheOrganizersAnswers(Method method, String path) {
        var query = path.equals("organizer-events")
                ? method == Method.GET ? Map.<String, Object>of() : Map.<String, Object>of(
                        "title", "x", "startsAt", "2026-02-10T10:00:00Z", "endsAt", "2026-02-10T11:00:00Z",
                        "place", "x", "capacity", 1, "description", "x")
                : Map.<String, Object>of("eventId", OPEN);
        assertThatThrownBy(() -> client.request(method, "app://self/" + path, query))
                .isInstanceOfSatisfying(ResourceException.class, e -> assertThat(e.code()).isEqualTo(401));
    }

    @Test
    void anotherDraftThanTheDiscardedStays() {
        actor.is(1);
        client.request(Method.DELETE, "app://self/event-discard", Map.of("eventId", DRAFT));

        refused(client.get("app://self/organizer-event?eventId=" + DRAFT), 404, "そのイベントは見つかりません");
        assertThat(client.get("app://self/organizer-event?eventId=1f0c0009-5b7e-4c3a-9d21-6a8e4f2b0009").code()).isEqualTo(200);
        assertThat(client.request(Method.DELETE, "app://self/event-discard", Map.of("eventId", DRAFT)).code()).isEqualTo(404);
    }

    @ParameterizedTest
    @CsvSource({
        "2026-02-10T10:05:00Z, 2026-02-10T11:00:00Z, 日時は 15 分刻みにしてください",
        "2026-02-10T10:00:00Z, 2026-02-10T10:00:00Z, 終わる日時は始まる日時より後にしてください",
        "2026-02-10T14:00:00Z, 2026-02-10T15:00:00Z, 終わる日時は始まる日時と同じ日にしてください",
    })
    void theTimesFollowTheRules(String startsAt, String endsAt, String message) {
        actor.is(1);
        refused(create(startsAt, endsAt, "1", "x", "x"), 400, message);
    }

    /** 23:45 in Japan is still the same day, though not in UTC. */
    @Test
    void theDayIsTheOneInJapan() {
        actor.is(1);
        assertThat(create("2026-02-09T23:00:00Z", "2026-02-10T14:45:00Z", "500", "x".repeat(60), "x".repeat(4000)).code()).isEqualTo(201);
    }

    @ParameterizedTest
    @CsvSource({"0, 1, 1", "501, 1, 1", "1, 61, 1", "1, 1, 4001", "1, 0, 1", "1, 1, 0"})
    void theSchemaRefusesWhatIsTooLittleOrTooMuch(String capacity, int title, int description) {
        actor.is(1);
        assertThatThrownBy(() -> create("2026-02-10T10:00:00Z", "2026-02-10T11:00:00Z", capacity, "x".repeat(title), "x".repeat(description)))
                .isInstanceOfSatisfying(ResourceException.class, e -> assertThat(e.code()).isEqualTo(400));
    }

    /** Left as it was without a word, an emptied field would look saved. */
    @ParameterizedTest
    @CsvSource({"title, ''", "startsAt, ''", "endsAt, ''", "capacity, ''", "capacity, x", "capacity, 0", "capacity, 501", "startsAt, 2026-02-30T10:00:00Z"})
    void anEditCannotEmptyAField(String field, String value) {
        actor.is(1);

        assertThatThrownBy(() -> client.request(Method.PUT, "app://self/event-edit", Map.of("eventId", DRAFT, field, value)))
                .isInstanceOfSatisfying(ResourceException.class, e -> {
                    assertThat(e.code()).isEqualTo(400);
                    assertThat(e.errors()).extracting(InputError::field).containsOnly(field);
                });
    }

    @ParameterizedTest
    @CsvSource({"'', x@example.net", "x, x", "x, ''"})
    void anApplicationNeedsANameAndAnEmail(String name, String email) {
        assertThatThrownBy(() -> apply(OPEN, name, email))
                .isInstanceOfSatisfying(ResourceException.class, e -> assertThat(e.code()).isEqualTo(400));
        assertThatThrownBy(() -> apply(OPEN, "x".repeat(51), "x@example.net")).isInstanceOf(ResourceException.class);
    }

    @Test
    void theFileHasTheApplicantsInOrderAndNoFormula() {
        actor.is(1);
        var file = (Download) client.get("app://self/applicants-csv?eventId=" + OPEN).content();

        assertThat(new String(file.content(), StandardCharsets.UTF_8)).isEqualTo("\uFEFF"
                + "\"名前\",\"メールアドレス\",\"申し込んだ日時\"\r\n"
                + "\"伊藤直子\",\"naoko@example.net\",\"2026-01-12 10:15\"\r\n"
                + "\"加藤翔\",\"sho@example.net\",\"2026-01-13 21:40\"\r\n"
                + "\"'=SUM(A1:A9)\",\"formula@example.net\",\"2026-01-14 08:00\"\r\n");
        assertThat(file.mediaType()).isEqualTo("text/csv;charset=UTF-8");
    }

    Response create(String startsAt, String endsAt, String capacity, String title, String description) {
        return client.request(Method.POST, "app://self/organizer-events", Map.of(
                "title", title, "startsAt", startsAt, "endsAt", endsAt, "place", "x", "capacity", capacity, "description", description));
    }
}
