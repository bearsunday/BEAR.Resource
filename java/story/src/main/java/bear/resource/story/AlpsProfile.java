package bear.resource.story;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The titles, the transitions and the states they return to of an ALPS profile. */
final class AlpsProfile {
    private final Map<String, JsonNode> descriptors = new LinkedHashMap<>();

    /** @param json nothing for an application without a profile */
    AlpsProfile(String json) {
        if (!json.isEmpty()) {
            collect(JsonMapper.shared().readTree(json).path("alps"));
        }
    }

    private void collect(JsonNode parent) {
        for (var descriptor : parent.path("descriptor")) {
            if (descriptor.path("id").isString()) {
                descriptors.putIfAbsent(descriptor.path("id").asString(), descriptor);
            }

            collect(descriptor);
        }
    }

    List<String> transitions() {
        return descriptors.entrySet().stream()
                .filter(it -> List.of("safe", "unsafe", "idempotent").contains(it.getValue().path("type").asString(""))).map(Map.Entry::getKey).toList();
    }

    boolean isSafe(String id) {
        return "safe".equals(text(id, "type"));
    }

    @Nullable String title(String id) {
        return text(id, "title");
    }

    /** The state a transition returns to. */
    @Nullable String returns(String transition) {
        var rt = text(transition, "rt");

        return rt == null ? null : rt.substring(rt.lastIndexOf('#') + 1);
    }

    private @Nullable String text(String id, String name) {
        var descriptor = descriptors.get(id);

        return descriptor == null || !descriptor.path(name).isString() ? null : descriptor.path(name).asString();
    }
}
