package orders;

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
            "Entrance", "app://self/",
            "ProductList", "app://self/products",
            "Cart", "app://self/cart",
            "Order", "app://self/order",
            "ShopOrderList", "app://self/shop-orders",
            "ShopOrder", "app://self/shop-order");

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
                    default -> link.rel().equals("doRemoveFromCart") ? "DELETE" : "PUT";
                };
                assertThat(link.method()).as(link.rel()).hasToString(expected);
            }
        });
    }

    /** No state of the ALPS leads to goCart: the answer of doCreateCart does. */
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
