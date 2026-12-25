package bear.resource.story;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The states and the transitions of an ALPS profile, and what they hold. */
final class AlpsProfile {
    private final Map<String, JsonNode> descriptors = new LinkedHashMap<>();
    private final List<String> lines;

    /** @param json nothing for an application without a profile */
    AlpsProfile(String json) {
        lines = json.lines().toList();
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
        return descriptors.keySet().stream().filter(this::isTransition).toList();
    }

    private boolean isTransition(String id) {
        return List.of("safe", "unsafe", "idempotent").contains(type(id));
    }

    /** Safe, unsafe, idempotent, or nothing for what is no transition. */
    String type(String id) {
        return Objects.requireNonNullElse(text(id, "type"), "");
    }

    /** What offers a transition, or is where one leads and holds something: a transition can lead to a file too. */
    List<String> states() {
        var led = transitions().stream().map(this::returns).filter(Objects::nonNull).toList();

        return descriptors.keySet().stream()
                .filter(id -> !isTransition(id) && (!transitionsOf(id).isEmpty() || led.contains(id) && !names(id).isEmpty())).toList();
    }

    List<String> transitionsOf(String state) {
        return children(descriptors.get(state)).filter(this::isTransition).toList();
    }

    /** What a state or a transition holds, without the transitions. What holds something itself has its names inside. */
    Names names(String id) {
        return names(descriptors.get(id), Set.of(id));
    }

    private Names names(JsonNode parent, Set<String> above) {
        var names = new Names();
        for (var child : parent.path("descriptor")) {
            var id = id(child);
            if (isTransition(id) || above.contains(id)) {
                continue;
            }

            var deeper = new HashSet<>(above);
            deeper.add(id);
            var inside = names(child, deeper);
            if (descriptors.get(id) instanceof JsonNode described && described != child) {
                inside.putAll(names(described, deeper));
            }

            names.add(id, inside);
        }

        return names;
    }

    private static Stream<String> children(JsonNode parent) {
        return parent.path("descriptor").valueStream().map(AlpsProfile::id);
    }

    private static String id(JsonNode descriptor) {
        var href = descriptor.path("href").asString("");

        return descriptor.path("id").asString(href.substring(href.lastIndexOf('#') + 1));
    }

    /** The line of a descriptor, or of what it holds, for the reader who opens the file; 0 when it is not found. */
    int line(String id, String child) {
        var at = lineOf("\"id\"\\s*:\\s*\"" + Pattern.quote(id) + '"', 0);
        var inside = child.isEmpty() ? 0 : lineOf("\"(id\"\\s*:\\s*\"|[^\"]*#)" + Pattern.quote(child) + '"', Math.max(at - 1, 0));

        return inside == 0 ? at : inside;
    }

    private int lineOf(String regex, int from) {
        var pattern = Pattern.compile(regex);
        for (var i = from; i < lines.size(); i++) {
            if (pattern.matcher(lines.get(i)).find()) {
                return i + 1;
            }
        }

        return 0;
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
