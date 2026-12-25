package clinic;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.LinkTemplate;
import bear.resource.Method;
import bear.resource.ResourceRegistry;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Each state links to exactly the transitions its ALPS descriptor names. */
@SpringBootTest
@ActiveProfiles("fake")
class AlpsTest {
    private static final Map<String, String> STATES = Map.of(
            "SlotList", "app://self/slots",
            "Questionnaire", "app://self/questionnaire",
            "Booking", "app://self/booking",
            "MyBookingList", "app://self/my-bookings",
            "Day", "app://self/day");

    @Autowired
    private ResourceRegistry registry;

    @Test
    void theLinksAreTheTransitions() throws IOException {
        var descriptors = descriptors();
        assertThat(STATES.keySet()).isEqualTo(descriptors.keySet().stream().filter(id -> id.matches("[A-Z].*")).collect(Collectors.toSet()));
        STATES.forEach((state, uri) -> {
            var transitions = new TreeSet<String>();
            for (var child : descriptors.get(state).path("descriptor")) {
                var id = child.path("href").asString().substring(1);
                if (id.matches("(go|do)[A-Z].*")) {
                    transitions.add(id);
                }
            }

            assertThat(registry.get(uri).links(Method.GET)).as(state).extracting(Link::rel).containsExactlyInAnyOrderElementsOf(transitions);
            for (var link : registry.get(uri).links(Method.GET)) {
                var expected = switch (descriptors.get(link.rel()).path("type").asString()) {
                    case "safe" -> "GET";
                    case "unsafe" -> "POST";
                    default -> "PUT";
                };
                assertThat(link.method()).as(link.rel()).hasToString(expected);
            }
        });
    }

    /** A name the ALPS has and the schema has not, or the other way round, is a change made on one side only. */
    @Test
    void theNamesOfAStateAreThoseOfItsBody() throws IOException {
        var descriptors = descriptors();
        for (var state : STATES.entrySet()) {
            var schema = registry.get(state.getValue()).handler(Method.GET).getAnnotation(JsonSchema.class).value();
            var names = new TreeSet<String>();
            addNames(JsonMapper.shared().readTree(new ClassPathResource("json_schema/" + schema).getInputStream()), names);

            assertThat(names).as(state.getKey()).isEqualTo(names(descriptors.get(state.getKey())));
        }
    }

    @Test
    void aTransitionTakesWhatItsAlpsSays() throws IOException {
        var descriptors = descriptors();
        for (var entry : registry.entries()) {
            entry.handlers().keySet().forEach(method -> entry.links(method).forEach(link -> {
                var target = registry.get(LinkTemplate.parse(link.href()).base());
                assertThat(target.parameters(link.method())).as(link.rel()).isEqualTo(names(descriptors.get(link.rel())));
            }));
        }
    }

    private static HashMap<String, JsonNode> descriptors() throws IOException {
        var descriptors = new HashMap<String, JsonNode>();
        for (var descriptor : JsonMapper.shared().readTree(new ClassPathResource("alps.json").getInputStream()).path("alps").path("descriptor")) {
            descriptors.put(descriptor.path("id").asString(), descriptor);
        }

        return descriptors;
    }

    /** What a descriptor holds, without the transitions. */
    private static Set<String> names(JsonNode descriptor) {
        var names = new TreeSet<String>();
        for (var child : descriptor.path("descriptor")) {
            var id = child.path("href").asString().substring(1);
            if (!id.matches("(go|do)[A-Z].*")) {
                names.add(id);
            }
        }

        return names;
    }

    /** The names of the values, however deep; a list or an object only holds them. */
    private static void addNames(JsonNode schema, Set<String> names) {
        schema.path("properties").propertyStream().forEach(property -> {
            var value = property.getValue();
            switch (value.path("type").asString("")) {
                case "array" -> addNames(value.path("items"), names);
                case "object" -> addNames(value, names);
                default -> names.add(property.getKey());
            }
        });
    }

    @Test
    void everyTransitionIsALinkSomewhere() throws IOException {
        var rels = new TreeSet<String>();
        for (var entry : registry.entries()) {
            entry.handlers().keySet().forEach(method -> entry.links(method).forEach(link -> rels.add(link.rel())));
        }

        var transitions = new TreeSet<String>();
        for (var descriptor : JsonMapper.shared().readTree(new ClassPathResource("alps.json").getInputStream()).path("alps").path("descriptor")) {
            if (descriptor.path("id").asString().matches("(go|do)[A-Z].*")) {
                transitions.add(descriptor.path("id").asString());
            }
        }

        assertThat(rels).isEqualTo(transitions);
    }
}
