package lending;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bear.resource.Method;
import bear.resource.ResourceClient;
import bear.resource.ResourceException;
import bear.resource.ResourceObserver;
import bear.resource.ResourceRegistry;
import bear.resource.Response;
import bear.resource.story.Story;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import lending.domain.SampleData;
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

/** The stories and their rules, by following the links of the app resources. It is Thursday 2026-01-15 in Japan. */
@SpringBootTest
@Import({World.class, Actor.class})
abstract class AbstractStoryTest {
    static final int SATO = 1;
    static final int SUZUKI = 2;
    static final int STAFF = 3;
    static final int TANAKA = 4;

    @Autowired
    private ResourceRegistry registry;

    @Autowired
    private ResourceClient.Options options;

    @Autowired
    private SampleData data;

    @Autowired
    World.MovableClock clock;

    @Autowired
    Actor.Acting actor;

    private ResourceClient client;

    static List<Story> stories() {
        return Story.load("/kata/stories.json");
    }

    @BeforeEach
    void startAgain() {
        clock.at(World.START);
        data.reset();
        client = new ResourceClient(registry, options.declared(ResourceObserver.NONE));
    }

    @ParameterizedTest
    @MethodSource("stories")
    void story(Story story) {
        var end = as(story.actor(), story.uri().substring("app://self".length()));

        assertThat(end.code()).as("code").isEqualTo(story.code());
        assertThat(end.uri().path()).as("path").isEqualTo(story.path());
        story.body().forEach((path, expected) -> is(end, path, expected));
    }

    Response as(Integer user, String uri) {
        actor.is(user);

        return client.get("app://self" + uri);
    }

    Response put(Integer user, String path, Map<String, String> query) {
        actor.is(user);

        return client.request(Method.PUT, "app://self" + path, query);
    }

    Response reserve(Integer user, String equipmentId, String startOn, String endOn) {
        actor.is(user);

        return client.request(Method.POST, "app://self/loans", Map.of("equipmentId", equipmentId, "startOn", startOn, "endOn", endOn));
    }

    static void is(Response response, String path, Object expected) {
        assertThat(value(response, path)).as(path).isEqualTo(String.valueOf(expected));
    }

    static String value(Response response, String path) {
        JsonNode node = JsonMapper.shared().valueToTree(response.content());
        for (var name : path.split("\\.")) {
            if (name.equals("#")) {
                return String.valueOf(node.size());
            }

            node = name.matches("\\d+") ? node.path(Integer.parseInt(name)) : node.path(name);
        }

        assertThat(node.isMissingNode()).as(path + " is there").isFalse();

        return node.isNull() ? "null" : node.asString();
    }

    String state(String loanId) {
        return value(as(STAFF, "/loan?loanId=" + loanId), "state");
    }

    private void later(int days) {
        clock.at(World.START.plus(Duration.ofDays(days)));
    }

    /** Nobody touches these loans. */
    @ParameterizedTest
    @CsvSource({
            "tanaka-projector, 3, reserved", "tanaka-projector, 4, ready", "tanaka-projector, 5, ready", "tanaka-projector, 6, lapsed",
            "sato-projector, 1, lent", "sato-projector, 2, overdue", "sato-table, 300, returned", "sato-drill-2, 300, cancelled"})
    void theDayAloneChangesTheState(String loanId, int days, String state) {
        later(days);

        assertThat(state(loanId)).isEqualTo(state);
    }

    @Test
    void theDayChangesAtMidnightInJapan() {
        clock.at(Instant.parse("2026-01-16T14:59:59Z"));
        assertThat(state("sato-projector")).isEqualTo("lent");
        clock.at(Instant.parse("2026-01-16T15:00:00Z"));
        assertThat(state("sato-projector")).isEqualTo("overdue");
    }

    /** One purpose over days, which the URI of a story cannot say. */
    @Test
    void aBorrowerReservesTakesAndReturnsLate() {
        var loan = value(reserve(SATO, "net-1", "2026-01-18", "2026-01-19"), "loanId");
        assertThat(put(STAFF, "/loan-hand-over", Map.of("loanId", loan)).code()).isEqualTo(409);

        later(3);
        is(as(STAFF, "/desk"), "ready.0.loanId", loan);
        assertThat(put(STAFF, "/loan-hand-over", Map.of("loanId", loan)).code()).isEqualTo(303);
        later(4);
        is(as(STAFF, "/desk"), "due.0.loanId", loan);
        later(6);
        assertThat(as(STAFF, "/loan?loanId=" + loan)).satisfies(late -> {
            is(late, "state", "overdue");
            is(late, "daysLate", 2);
        });
        assertThat(reserve(SATO, "table-1", "2026-01-24", "2026-01-24").code()).isEqualTo(409);
        is(as(STAFF, "/loan?loanId=" + loan + "#link=self:doReturnLoan"), "returnedOn", "2026-01-21");
    }

    /** The search, the page of the equipment and the reservation have to agree on every day. */
    @ParameterizedTest
    @ValueSource(strings = {"projector-1", "speaker-1", "tent-1", "tent-2", "drill-1", "sewing-1"})
    void theSearchTheEquipmentAndTheReservationAgree(String equipmentId) {
        for (var i = 0; i < 8; i++) {
            var day = "2026-01-" + (15 + i);
            startAgain();
            var item = as(TANAKA, "/equipment?equipmentId=" + equipmentId + "&startOn=" + day);
            var name = java.net.URLEncoder.encode(value(item, "name"), java.nio.charset.StandardCharsets.UTF_8);
            var availability = value(item, "availability");

            is(as(TANAKA, "/equipments?keyword=" + name + "&startOn=" + day), "equipments.0.availability", availability);
            is(as(TANAKA, "/equipments?free=true&keyword=" + name + "&startOn=" + day), "equipments.#", availability.equals("free") ? 1 : 0);
            assertThat(reserve(TANAKA, equipmentId, day, day).code()).as(day).isEqualTo(availability.equals("free") ? 201 : 409);
        }
    }

    @Test
    void anOverdueLoanTakesTheEquipmentUntilTodayEveryDay() {
        for (var day : List.of("2026-01-15", "2026-01-16")) {
            clock.at(Instant.parse(day + "T03:00:00Z"));
            is(as(TANAKA, "/equipment?equipmentId=sewing-1&startOn=" + day), "availability", "taken");
        }

        is(as(TANAKA, "/equipment?equipmentId=sewing-1"), "taken.0.endOn", "2026-01-16");
        is(as(TANAKA, "/equipment?equipmentId=sewing-1"), "taken.0.overdue", true);
    }

    @Test
    void anEarlyReturnAndACancelFreeTheDays() {
        assertThat(reserve(TANAKA, "projector-1", "2026-01-15", "2026-01-15").code()).isEqualTo(409);
        put(STAFF, "/loan-return", Map.of("loanId", "sato-projector"));
        assertThat(reserve(TANAKA, "projector-1", "2026-01-15", "2026-01-15").code()).isEqualTo(201);

        assertThat(reserve(TANAKA, "tent-1", "2026-01-16", "2026-01-16").code()).isEqualTo(409);
        put(SATO, "/loan-cancel", Map.of("loanId", "sato-tent"));
        assertThat(reserve(TANAKA, "tent-1", "2026-01-16", "2026-01-16").code()).isEqualTo(201);
    }

    @ParameterizedTest
    @CsvSource({"sato-tent, /loan-cancel", "sato-tent, /loan-hand-over", "sato-projector, /loan-return"})
    void onceMoreIsTheSame(String loanId, String path) {
        assertThat(put(STAFF, path, Map.of("loanId", loanId)).code()).isEqualTo(303);
        var once = as(STAFF, "/loan?loanId=" + loanId).content();
        assertThat(put(STAFF, path, Map.of("loanId", loanId)).code()).isEqualTo(303);

        assertThat(as(STAFF, "/loan?loanId=" + loanId).content()).isEqualTo(once);
    }

    @Test
    void theDayOfTheReturnStays() {
        put(STAFF, "/loan-return", Map.of("loanId", "sato-projector"));
        later(1);
        put(STAFF, "/loan-return", Map.of("loanId", "sato-projector"));

        is(as(STAFF, "/loan?loanId=sato-projector"), "returnedOn", "2026-01-15");
    }

    @ParameterizedTest
    @CsvSource({
            "sato-projector, /loan-cancel, lent", "sato-table, /loan-cancel, returned", "tanaka-projector, /loan-hand-over, reserved",
            "sato-drill, /loan-hand-over, lapsed", "sato-drill-2, /loan-hand-over, cancelled", "sato-speaker, /loan-hand-over, ready",
            "tanaka-projector, /loan-return, reserved", "sato-drill-2, /loan-return, cancelled"})
    void aRefusedChangeChangesNothing(String loanId, String path, String state) {
        var refused = put(STAFF, path, Map.of("loanId", loanId));

        assertThat(refused.code()).isEqualTo(409);
        is(refused, "state", state);
        assertThat(state(loanId)).isEqualTo(state);
    }

    @ParameterizedTest
    @CsvSource({
            "2026-01-16, 303, 2026-01-16", "2026-01-15, 400, 2026-01-16", "2026-01-18, 303, 2026-01-18",
            "2026-01-19, 409, 2026-01-16", "2026-01-20, 400, 2026-01-16"})
    void theLastDayMovesOnlyWithinTheRules(String endOn, int code, String then) {
        assertThat(put(SATO, "/loan-extend", Map.of("loanId", "sato-projector", "endOn", endOn)).code()).isEqualTo(code);
        is(as(SATO, "/loan?loanId=sato-projector"), "endOn", then);
    }

    @Test
    void whoIsLateWithOneThingExtendsNoOther() {
        var net = value(reserve(SATO, "net-1", "2026-01-15", "2026-01-17"), "loanId");
        put(STAFF, "/loan-hand-over", Map.of("loanId", net));
        later(2);
        var refused = put(SATO, "/loan-extend", Map.of("loanId", net, "endOn", "2026-01-18"));
        assertThat(refused.code()).isEqualTo(409);
        is(refused, "message", "返していない備品があるため、延ばせません。先に返してください");
        put(STAFF, "/loan-return", Map.of("loanId", "sato-projector"));

        assertThat(put(SATO, "/loan-extend", Map.of("loanId", net, "endOn", "2026-01-18")).code()).isEqualTo(303);
    }

    @ParameterizedTest
    @CsvSource({
            "2026-04-15, 2026-04-15, 201", "2026-04-16, 2026-04-16, 400", "2026-01-24, 2026-01-30, 201", "2026-01-24, 2026-01-31, 400",
            "2026-01-25, 2026-01-24, 400", "2026-01-15, 2026-01-15, 201"})
    void aReservationIsWithinTheDays(String startOn, String endOn, int code) {
        assertThat(reserve(SATO, "table-1", startOn, endOn).code()).isEqualTo(code);
    }

    @Test
    void whatIsBrokenIsNotHandedOverAndTheReservationStaysForWhenItWorks() {
        put(STAFF, "/equipment-trouble", Map.of("equipmentId", "tent-1", "trouble", "破れました"));
        assertThat(value(put(STAFF, "/loan-hand-over", Map.of("loanId", "sato-tent")), "message")).contains("壊れています");
        is(as(SATO, "/loan?loanId=sato-tent"), "obstacle", "broken");
        put(STAFF, "/equipment-repair", Map.of("equipmentId", "tent-1"));

        assertThat(put(STAFF, "/loan-hand-over", Map.of("loanId", "sato-tent")).code()).isEqualTo(303);
    }

    @ParameterizedTest
    @CsvSource({
            "/desk, GET", "/equipment-loans?equipmentId=tent-1, GET", "/loan-hand-over?loanId=sato-tent, PUT",
            "/loan-return?loanId=sato-projector, PUT", "/equipment-trouble?equipmentId=tent-1&trouble=x, PUT",
            "/equipment-repair?equipmentId=tent-2, PUT"})
    void onlyTheStaffDoesTheWorkOfTheDesk(String uri, Method method) {
        actor.is(SATO);
        assertThat(client.request(method, "app://self" + uri).code()).isEqualTo(403);
        actor.is(null);
        assertThatThrownBy(() -> client.request(method, "app://self" + uri))
                .isInstanceOfSatisfying(ResourceException.class, e -> assertThat(e.code()).isEqualTo(401));
    }

    @Test
    void theLoanOfSomeoneElseIsNotFound() {
        for (var path : List.of("/loan-cancel", "/loan-extend")) {
            assertThat(put(SATO, path, Map.of("loanId", "tanaka-projector", "endOn", "2026-01-21")).code()).isEqualTo(404);
        }

        assertThat(state("tanaka-projector")).isEqualTo("reserved");
    }

    /** What a form sends for the fields nobody filled in. */
    @Test
    void anEmptyConditionIsNone() {
        is(as(SATO, "/equipments?keyword=&category=&startOn=&endOn=&page=1"), "count", 10);
        actor.is(SATO);
        assertThatThrownBy(() -> reserve(SATO, "table-1", "2026-01-24", ""))
                .isInstanceOfSatisfying(ResourceException.class, e -> assertThat(e.code()).isEqualTo(400));
    }

    @Test
    void theOthersSeeWhenButNotWho() {
        assertThat(String.valueOf(as(SATO, "/equipment?equipmentId=projector-2").content())).doesNotContain("田中").doesNotContain("090");
    }
}
