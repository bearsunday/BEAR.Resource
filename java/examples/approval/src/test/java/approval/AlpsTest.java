package approval;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.Link;
import bear.resource.Method;
import bear.resource.ResourceRegistry;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeSet;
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
            "MyRequestList", "app://self/requests",
            "Request", "app://self/request",
            "ApprovalInbox", "app://self/inbox",
            "Review", "app://self/review",
            "ApproveConfirm", "app://self/approve-confirm",
            "History", "app://self/request-history");

    @Autowired
    private ResourceRegistry registry;

    @Test
    void theLinksAreTheTransitions() throws IOException {
        var descriptors = new HashMap<String, JsonNode>();
        for (var descriptor : JsonMapper.shared().readTree(new ClassPathResource("alps.json").getInputStream())
                .path("alps").path("descriptor")) {
            descriptors.put(descriptor.path("id").asString(), descriptor);
        }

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
                    default -> link.rel().equals("doDeleteRequest") ? "DELETE" : "PUT";
                };
                assertThat(link.method()).as(link.rel()).hasToString(expected);
            }
        });
    }
}
