package clinic;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.Method;
import bear.resource.ResourceClient;
import bear.resource.ResourceException;
import bear.resource.ResourceObserver;
import bear.resource.ResourceRegistry;
import bear.resource.Response;
import bear.resource.story.Story;
import clinic.domain.SampleData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The stories and their rules, by following the links of the app resources. */
@SpringBootTest
@Import({World.class, ActingUser.class})
abstract class AbstractStoryTest {
    static final String SATOS = "b0c00003-3c1f-4d52-8a90-5b7e1f2a0003";
    static final String TAKAHASHIS = "b0c00005-3c1f-4d52-8a90-5b7e1f2a0005";

    /** With the second doctor. */
    static final String WATANABES = "b0c00007-3c1f-4d52-8a90-5b7e1f2a0007";

    @Autowired
    private ResourceRegistry registry;

    @Autowired
    private ResourceClient.Options options;

    @Autowired
    private SampleData data;

    @Autowired
    ActingUser.Actor actor;

    ResourceClient client;

    static List<Story> stories() {
        return Story.load("/stories.json");
    }

    @BeforeEach
    void startAgain() {
        data.reset();
        actor.is(null);
        client = new ResourceClient(registry, options.declared(ResourceObserver.NONE));
    }

    @ParameterizedTest
    @MethodSource("stories")
    void story(Story story) {
        actor.is(story.actor());
        try {
            var end = client.get(story.uri());
            assertThat(end.code()).as("code").isEqualTo(story.code());
            assertThat(end.uri().path()).as("path").isEqualTo(story.path());
            assertBody(end.content(), story);
        } catch (ResourceException e) {
            assertThat(e.code()).as(e.getMessage()).isEqualTo(story.code());
            assertBody(Map.of("errors", e.errors()), story);
        }
    }

    static void assertBody(Object body, Story story) {
        story.body().forEach((path, expected) -> assertThat(value(body, path)).as(path).isEqualTo(expected == null ? "" : String.valueOf(expected)));
    }

    /** "slots.0.time" and, for how many there are, "slots.#". */
    static String value(Object body, String path) {
        JsonNode node = JsonMapper.shared().valueToTree(body);
        for (var name : path.split("\\.")) {
            if (name.equals("#")) {
                return String.valueOf(node.size());
            }

            node = name.matches("\\d+") ? node.path(Integer.parseInt(name)) : node.path(name);
        }

        assertThat(node.isMissingNode()).as(path + " is there").isFalse();

        return node.asString();
    }

    Response book(String date, String time) {
        return client.request(Method.POST, "app://self/bookings", Map.of(
                "doctorId", 1, "date", date, "time", time, "symptoms", "熱"));
    }

    /** 30 days ahead is a Saturday, so the last day is the Friday before it. */
    @Test
    void theLastDayToBook() {
        actor.is(ActingUser.NAKAMURA);
        assertThat(book("2026-02-13", "16:30").code()).isEqualTo(201);
        assertThat(book("2026-02-14", "16:30").code()).isEqualTo(400);
        assertThat(book("2026-02-16", "16:30").code()).isEqualTo(409);
    }

    @Test
    void theSlotsAreThoseOfOneDoctor() {
        actor.is(ActingUser.RECEPTION);
        assertThat(value(client.get("app://self/slots?date=2026-01-16&doctorId=2").content(), "slots.1.open")).isEqualTo("true");
        var back = client.get("app://self/booking?bookingId=" + WATANABES + "#link=self:goSlotList").content();
        assertThat(value(back, "doctorName")).isEqualTo("佐々木先生");
        assertThat(value(back, "slots.6.open")).isEqualTo("false");
    }

    @Test
    void aTransitionDoneTwiceIsDoneOnce() {
        actor.is(ActingUser.RECEPTION);
        for (var path : List.of("booking-arrive", "booking-arrive", "booking-finish", "booking-finish")) {
            assertThat(client.request(Method.PUT, "app://self/" + path, Map.of("bookingId", SATOS)).code()).as(path).isEqualTo(303);
        }

        assertThat(value(client.get("app://self/booking?bookingId=" + SATOS).content(), "symptoms")).isEqualTo("昨日から喉が痛い");

        for (var i = 0; i < 2; i++) {
            assertThat(client.request(Method.PUT, "app://self/booking-cancel", Map.of("bookingId", TAKAHASHIS)).code()).isEqualTo(303);
        }
    }

    @Test
    void theOtherBookingsStayAsTheyWere() {
        actor.is(ActingUser.RECEPTION);
        client.request(Method.PUT, "app://self/booking-cancel", Map.of("bookingId", SATOS));

        assertThat(value(client.get("app://self/day").content(), "bookings.#")).isEqualTo("3");
        assertThat(value(client.get("app://self/booking?bookingId=" + TAKAHASHIS).content(), "status")).isEqualTo("booked");
    }

    /** Taken from the registry, so that a resource nobody thought of is asked, too. */
    @Test
    void withoutASignInOnlyTheSlotsAnswer() {
        var answered = new ArrayList<String>();
        for (var entry : registry.entries()) {
            if (!entry.uri().startsWith("app://")) {
                continue;
            }

            for (var method : entry.handlers().keySet()) {
                try {
                    client.request(method, entry.uri(), Map.of(
                            "bookingId", TAKAHASHIS, "doctorId", 1, "date", "2026-01-16", "time", "09:00", "symptoms", "熱"));
                    answered.add(method + " " + entry.uri());
                } catch (ResourceException e) {
                    assertThat(e.code()).as(entry.uri()).isEqualTo(401);
                }
            }
        }

        assertThat(answered).containsExactly("GET app://self/slots");
        assertThat(JsonMapper.shared().writeValueAsString(client.get("app://self/slots?date=2026-01-16").content())).doesNotContain("高橋");
    }

    @Test
    void anotherPatientChangesNothing() {
        actor.is(ActingUser.NAKAMURA);
        for (var bookingId : List.of(TAKAHASHIS, WATANABES)) {
            assertThat(client.request(Method.PUT, "app://self/booking-cancel", Map.of("bookingId", bookingId)).code()).isEqualTo(404);
        }

        for (var path : List.of("booking-arrive", "booking-finish")) {
            assertThat(client.request(Method.PUT, "app://self/" + path, Map.of("bookingId", SATOS)).code()).isEqualTo(403);
        }

        actor.is(ActingUser.RECEPTION);
        for (var bookingId : List.of(TAKAHASHIS, WATANABES, SATOS)) {
            assertThat(value(client.get("app://self/booking?bookingId=" + bookingId).content(), "status")).isEqualTo("booked");
        }

        assertThat(book("2026-01-16", "09:00").code()).isEqualTo(403);
    }
}
