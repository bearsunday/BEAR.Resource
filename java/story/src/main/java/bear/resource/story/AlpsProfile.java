package bear.resource.story;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The states and the transitions of an ALPS profile, and what they hold. */
final class AlpsProfile {
    private final Map<String, JsonNode> descriptors = new LinkedHashMap<>();
    private final List<String> lines;
    private final Set<String> named;

    /** @param json nothing for an application without a profile */
    AlpsProfile(String json) {
        this(json, Set.of());
    }

    /** @param named what is known to be a state */
    AlpsProfile(String json, Set<String> named) {
        this.named = Set.copyOf(named);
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
        var led = led();

        return descriptors.keySet().stream().filter(id -> !isTransition(id) && !isGroup(id, led))
                .filter(id -> !transitionsOf(id).isEmpty() || led.contains(id) && !names(id).isEmpty()).toList();
    }

    /** With those of its rows. */
    List<String> transitionsOf(String state) {
        return holders(state).stream().flatMap(id -> children(descriptors.get(id))).filter(this::isTransition).distinct().toList();
    }

    private Set<String> led() {
        return transitions().stream().map(this::returns).filter(Objects::nonNull).collect(Collectors.toSet());
    }

    /** What no transition leads to and another descriptor holds, such as the rows of a list, is a part of that one. */
    private boolean isGroup(String id, Set<String> led) {
        return !named.contains(id) && !led.contains(id) && descriptors.entrySet().stream()
                .filter(holder -> !holder.getKey().equals(id) && !isTransition(holder.getKey()))
                .anyMatch(holder -> holder.getValue().path("descriptor").valueStream().filter(child -> id(child).equals(id))
                        // A descriptor that only encloses states does not hold them
                        .anyMatch(child -> child.path("href").isString() || led.contains(holder.getKey())
                                || children(holder.getValue()).anyMatch(this::isTransition)));
    }

    /** The descriptor and the groups in it. */
    private Set<String> holders(String id) {
        var led = led();
        var holders = new LinkedHashSet<>(Set.of(id));
        var next = new ArrayDeque<>(holders);
        while (!next.isEmpty()) {
            children(descriptors.get(next.remove())).filter(child -> descriptors.containsKey(child) && !isTransition(child) && isGroup(child, led))
                    .filter(holders::add).forEach(next::add);
        }

        return holders;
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
        var holder = descriptors.containsKey(id)
                ? holders(id).stream().filter(it -> children(descriptors.get(it)).anyMatch(child::equals)).findFirst().orElse(id) : id;
        var at = lineOf("\"id\"\\s*:\\s*\"" + Pattern.quote(holder) + '"', 0);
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
