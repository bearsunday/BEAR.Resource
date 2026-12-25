package bear.resource.story;

import bear.resource.AppUri;
import bear.resource.LinkStep;
import bear.resource.Method;
import bear.resource.ResourceObserver;
import java.time.OffsetDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

/** Records the requests of one story, on one thread, in the JSON of Koriym.SemanticLogger and the schemas of BEAR.EventSourcing. */
public final class SemanticLog implements ResourceObserver {
    private static final String ENVELOPE = "https://koriym.github.io/Koriym.SemanticLogger/schemas/semantic-log.json";
    private static final String CONTEXT = "https://bearsunday.github.io/BEAR.EventSourcing/schemas/";

    private final List<Map<String, Object>> roots = new ArrayList<>();
    private final Deque<Map<String, Object>> open = new ArrayDeque<>();
    private final Map<String, Integer> sequence = new HashMap<>();

    @Override
    public Scope linkRequest(Method method, AppUri uri, List<LinkStep> links) {
        var context = request(method, uri);
        context.put("links", links.stream().map(LinkStep::toString).toList());
        context.put("timestamp", OffsetDateTime.now().toString());

        return open("link", context);
    }

    @Override
    public Scope resourceRequest(Method method, AppUri uri) {
        var context = request(method, uri);
        context.put("params", uri.query());
        context.put("timestamp", OffsetDateTime.now().toString());
        context.put("replayable", true);

        return open("resource", context);
    }

    /** The log so far, which starts again empty. */
    public String flush() {
        if (!open.isEmpty()) {
            throw new IllegalStateException("A request is still open");
        }

        var json = JsonMapper.shared().writeValueAsString(Map.of("$schema", ENVELOPE, "log", roots));
        roots.clear();
        sequence.clear();

        return json;
    }

    private static Map<String, Object> request(Method method, AppUri uri) {
        var context = new LinkedHashMap<String, Object>();
        context.put("uri", uri.base());
        context.put("method", method.name());

        return context;
    }

    private Scope open(String kind, Map<String, Object> context) {
        var entry = entry(kind + "_request", kind + "-request.json", context);
        var children = new ArrayList<Map<String, Object>>();
        entry.put("log", children);
        siblings().add(entry);
        open.push(entry);
        var start = System.nanoTime();

        return new Scope() {
            @Override
            public void close(int code) {
                end(new LinkedHashMap<>(Map.of("code", code)));
            }

            @Override
            public void fail(RuntimeException exception) {
                end(new LinkedHashMap<>(Map.of("exception", Map.of(
                        "class", exception.getClass().getName(), "message", String.valueOf(exception.getMessage())))));
            }

            private void end(Map<String, Object> result) {
                result.put("durationMs", (System.nanoTime() - start) / 1_000_000.0);
                if (children.isEmpty()) {
                    entry.remove("log");
                }

                entry.put("close", entry(kind + "_response", kind + "-response.json", result));
                open.pop();
            }
        };
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> siblings() {
        return open.isEmpty() ? roots : (List<Map<String, Object>>) open.element().get("log");
    }

    private Map<String, Object> entry(String type, String schema, Map<String, Object> context) {
        var entry = new LinkedHashMap<String, Object>();
        entry.put("id", type + '_' + sequence.merge(type, 1, Integer::sum));
        entry.put("type", type);
        entry.put("schemaUrl", CONTEXT + schema);
        entry.put("context", context);

        return entry;
    }
}
