package street;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.Link;
import bear.resource.ResourceRegistry;
import java.io.IOException;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.json.JsonMapper;

/** Every transition of alps.json is a link of some resource, and there is no other. */
@ActiveProfiles("fake")
class AlpsTest extends AbstractStreetTest {
    @Autowired
    private ResourceRegistry registry;

    @Test
    void theLinksAreTheTransitions() throws IOException {
        var alps = JsonMapper.shared().readTree(new ClassPathResource("alps.json").getInputStream());
        var transitions = alps.at("/alps/descriptor").valueStream()
                .filter(descriptor -> !descriptor.path("type").asString("semantic").equals("semantic"))
                .map(descriptor -> descriptor.path("id").asString())
                .collect(Collectors.toSet());
        var links = registry.entries().stream()
                .flatMap(entry -> entry.handlers().keySet().stream().flatMap(method -> entry.links(method).stream()))
                .map(Link::rel).collect(Collectors.toSet());

        // The homepage of another site reads the feed: no screen leads there
        transitions.remove("goNoticeFeed");
        assertThat(links).isEqualTo(transitions);
    }
}
