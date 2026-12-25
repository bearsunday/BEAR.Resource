package bear.resource.story;

import bear.resource.Default;
import bear.resource.Link;
import bear.resource.LinkTemplate;
import bear.resource.Method;
import bear.resource.ResourceRegistry;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.json.JsonMapper;

/**
 * Compares the design, an ALPS profile, with the resources of {@code app://}: the states with the resources, the transitions
 * with the links, what a transition takes with the parameters, and what a state holds with the JSON Schema of the answer.
 *
 * <pre>
 * &#64;Test
 * void theApplicationIsWhatTheDesignSays() {
 *     new AlpsContract(registry).verify();
 * }
 * </pre>
 *
 * <p>Which resource is which state is not written anywhere: {@code goTodo} returns to {@code #Todo}, and the {@code @Link}
 * of that name leads to the resource.
 *
 * <p>It compares names. Whether a parameter is used, and what a value has to be, only a story shows.
 */
public final class AlpsContract {
    private final ResourceRegistry registry;
    private final String alpsFile;
    private final String schemaDir;
    private final Map<String, String> resources = new TreeMap<>();
    private final Map<String, String> exceptions = new LinkedHashMap<>();

    /** The profile is {@code alps.json} and the schemas are in {@code json_schema/}, both on the class path. */
    public AlpsContract(ResourceRegistry registry) {
        this(registry, "alps.json", "json_schema/");
    }

    public AlpsContract(ResourceRegistry registry, String alpsFile, String schemaDir) {
        this.registry = registry;
        this.alpsFile = alpsFile;
        this.schemaDir = schemaDir;
    }

    /** Says which resource a state is, where no link of the application leads to it. */
    public AlpsContract state(String state, String uri) {
        resources.put(state, uri);

        return this;
    }

    /**
     * Allows one difference. When it is no longer there, {@link #verify} fails until this is removed.
     *
     * @param difference the line {@link #verify} tells it by
     * @param reason why it is meant, for the one who reads it later
     */
    public AlpsContract except(String difference, String reason) {
        if (reason.isBlank()) {
            throw new IllegalArgumentException("Say why it is meant: " + difference);
        }

        exceptions.put(difference, reason);

        return this;
    }

    /** @throws AssertionError with every difference, and where each is in the design and in the code */
    public void verify() {
        var differences = new Comparison().run();
        StoryOutput.write(StoryOutput.DIR.resolve(StoryOutput.CONTRACT), JsonMapper.shared().writeValueAsString(
                differences.stream().map(it -> new Told(it.text(), exceptions.getOrDefault(it.text(), ""))).toList()));
        var told = differences.stream().map(Difference::text).toList();
        var problems = new ArrayList<String>();
        differences.stream().filter(it -> !exceptions.containsKey(it.text())).forEach(it -> problems.add(it.toString()));
        exceptions.keySet().stream().filter(it -> !told.contains(it)).forEach(it -> problems.add(it + "\n      is excepted, and is no difference: remove the exception"));
        if (!problems.isEmpty()) {
            throw new AssertionError("The application is not what " + alpsFile + " says:\n\n  " + String.join("\n\n  ", problems)
                    + "\n\nWhat is meant: .except(\"the line\", \"why\")");
        }
    }

    /**
     * A difference, as the last run left it for {@link StoryDocs}.
     *
     * @param reason why it is meant, or nothing when it is not
     */
    record Told(String text, String reason) {
        /** @return null when no test compared the design */
        static @Nullable List<Told> read(String json) {
            return json.isEmpty() ? null : List.of(JsonMapper.shared().readValue(json, Told[].class));
        }
    }

    /**
     * @param text says it in one line, with no place in it, so that it stays the same while the files change around it
     * @param design the file and the line
     * @param code the method or the schema
     */
    record Difference(String text, String design, String code) {
        @Override
        public String toString() {
            return text + "\n      design: " + design + "\n      code:   " + code;
        }
    }

    /** A link and where it stands. */
    private record Placed(String uri, Method method, Link link, LinkTemplate template) {
    }

    private final class Comparison {
        private final AlpsProfile alps = new AlpsProfile(new String(Fixtures.read('/' + alpsFile), StandardCharsets.UTF_8), resources.keySet());
        private final List<Placed> links = new ArrayList<>();
        private final Map<String, String> uris = new TreeMap<>(resources);
        private final List<Difference> differences = new ArrayList<>();

        private List<Difference> run() {
            for (var entry : registry.entries()) {
                if (entry.uri().startsWith("app:")) {
                    entry.handlers().keySet().forEach(method -> entry.links(method)
                            .forEach(link -> links.add(new Placed(entry.uri(), method, link, LinkTemplate.parse(link.href())))));
                }
            }

            findStates();
            compareStates();
            compareTransitions();
            compareLinks();

            return differences.stream().distinct().toList();
        }

        private void findStates() {
            for (var placed : links) {
                var state = alps.returns(placed.link().rel());
                if (state == null || !alps.isSafe(placed.link().rel()) || !alps.states().contains(state)) {
                    continue;
                }

                var other = uris.putIfAbsent(state, placed.template().base());
                if (other != null && !other.equals(placed.template().base())) {
                    add(placed.link().rel() + " leads to " + placed.template().base() + ", and " + state + " is " + other, state, "", placed.uri(), placed.method());
                }
            }

            var led = new HashSet<>(uris.values());
            links.forEach(placed -> led.add(placed.template().base()));
            for (var entry : registry.entries()) {
                entry.handlers().keySet().forEach(method -> entry.embeds(method).forEach(embed -> led.add(LinkTemplate.parse(embed.src()).base())));
            }

            for (var entry : registry.entries()) {
                if (entry.uri().startsWith("app:") && entry.handlers().containsKey(Method.GET) && !led.contains(entry.uri())) {
                    add(entry.uri() + " answers GET, and is no state", "", "", entry.uri(), Method.GET);
                }
            }
        }

        private void compareStates() {
            for (var state : alps.states()) {
                var uri = uris.get(state);
                if (uri == null) {
                    add(state + " is a state, and no @Link leads to its resource", state, "", "", null);
                    continue;
                }

                var rels = links.stream().filter(placed -> placed.uri().equals(uri) && placed.method() == Method.GET).map(placed -> placed.link().rel()).toList();
                var transitions = alps.transitionsOf(state);
                transitions.stream().filter(it -> !rels.contains(it)).forEach(it -> add(state + " has " + it + ", and " + uri + " does not", state, it, uri, Method.GET));
                rels.stream().filter(it -> alps.transitions().contains(it) && !transitions.contains(it))
                        .forEach(it -> add(uri + " has " + it + ", and " + state + " does not", state, "", uri, Method.GET));
                var design = alps.names(state);
                var body = BodyNames.of(registry, uri, Method.GET, schemaDir);
                var file = body.from().substring(body.from().lastIndexOf('/') + 1);
                if (design.isEmpty()) {
                    continue;
                }

                if (body.from().isEmpty()) {
                    add(uri + " does not say what it answers: it has no @JsonSchema, and its Resource has no type", state, "", uri, Method.GET);
                    continue;
                }

                design.missingIn(body.all()).forEach(it -> add(state + " has " + it + ", and " + file + " does not", state, it, body.from()));
                body.names().asFarAs(design).missingIn(design).forEach(it -> add(file + " has " + it + ", and " + state + " does not", state, "", body.from()));
                body.embedded().forEach((rel, embedded) -> {
                    var names = new Names();
                    names.add(rel, embedded.all());
                    names.asFarAs(design).missingIn(design).forEach(it -> add("embed:" + rel + " has " + it + ", and " + state + " does not", state, "", uri, Method.GET));
                });
            }
        }

        private void compareTransitions() {
            var rels = links.stream().map(placed -> placed.link().rel()).toList();
            var offered = new HashSet<String>();
            alps.states().forEach(state -> offered.addAll(alps.transitionsOf(state)));
            alps.transitions().stream().filter(it -> !rels.contains(it) && !offered.contains(it)).forEach(it -> add(it + " is a transition, and no @Link has the rel", it, "", "", null));
            for (var placed : links) {
                var rel = placed.link().rel();
                var method = placed.link().method();
                var type = alps.type(rel);
                if (!alps.transitions().contains(rel)) {
                    // What a crawl collects is a part of the state, not a way out of it
                    if (placed.link().crawl().isEmpty()) {
                        add(placed.uri() + " has " + rel + ", and the design does not", "", "", placed.uri(), placed.method());
                    }

                    continue;
                }

                if (!types(method).contains(type)) {
                    add(rel + " is " + type + ", and the @Link of " + placed.uri() + " is " + method, rel, "", placed.uri(), placed.method());
                }
            }
        }

        private void compareLinks() {
            for (var placed : links) {
                var rel = placed.link().rel();
                if (!alps.transitions().contains(rel)) {
                    continue;
                }

                var target = registry.get(placed.template().base());
                var method = placed.link().method();
                var takes = alps.names(rel);
                var design = takes.all();
                // ?token={applicationToken}: the link says which name of the design the parameter is
                var parameters = new Names();
                target.inputs(method).stream().filter(it -> !placed.template().constants().containsKey(it.getName())).forEach(it -> {
                    var value = placed.template().variables().getOrDefault(it.getName(), it.getName());
                    parameters.add(design.contains(value) ? value : it.getName(), columns(it.getParameterizedType(), Set.of()));
                });
                var where = method + " " + target.uri();
                takes.missingIn(parameters).forEach(it -> add(rel + " takes " + it + ", and " + where + " does not", rel, it, target.uri(), method));
                parameters.missingIn(takes).forEach(it -> add(where + " takes " + it + ", and " + rel + " does not", rel, "", target.uri(), method));
                forgotten(placed, target).stream().filter(parameters::containsKey).filter(design::contains)
                        .forEach(it -> add(rel + " takes " + it + ", and the @Link of " + placed.uri() + " does not say it", rel, it, placed.uri(), placed.method()));
            }
        }

        /**
         * What the one who follows the link has to be told: what the state has and the link does not pass on, and what a GET
         * requires. The fields of a form are left to the form, and a parameter with a default, such as the page, to its default.
         */
        private Set<String> forgotten(Placed placed, ResourceRegistry.Entry target) {
            var method = placed.link().method();
            if (method == Method.PUT) {
                return Set.of();
            }

            var forgotten = new HashSet<String>();
            target.inputs(method).stream().filter(it -> !it.isAnnotationPresent(Default.class)).forEach(it -> forgotten.add(it.getName()));
            var body = BodyNames.of(registry, placed.uri(), placed.method(), schemaDir).names();
            var required = method == Method.GET ? target.required(method) : Set.of();
            // A name inside a list is that of a row, and there it often means something else
            forgotten.removeIf(it -> !required.contains(it) && !(body.containsKey(it) && body.get(it).isEmpty()));
            forgotten.removeAll(placed.template().names());

            return forgotten;
        }

        /** HTTP leaves it to the resource whether a PATCH can be repeated. */
        private static List<String> types(Method method) {
            return switch (method) {
                case GET -> List.of("safe");
                case POST -> List.of("unsafe");
                case PATCH -> List.of("unsafe", "idempotent");
                case PUT, DELETE -> List.of("idempotent");
            };
        }

        /** The names in a row of a list; none for anything else. */
        private static Names columns(Type type, Set<Class<?>> above) {
            var columns = new Names();
            if (type instanceof ParameterizedType list && list.getRawType() == List.class
                    && list.getActualTypeArguments()[0] instanceof Class<?> row && row.isRecord() && !above.contains(row)) {
                var deeper = new HashSet<>(above);
                deeper.add(row);
                for (var column : row.getRecordComponents()) {
                    columns.add(column.getName(), columns(column.getGenericType(), deeper));
                }
            }

            return columns;
        }

        private void add(String text, String id, String child, String uri, @Nullable Method method) {
            add(text, id, child, method == null ? "none" : code(uri, method));
        }

        private void add(String text, String id, String child, String code) {
            var line = id.isEmpty() ? 0 : alps.line(id, child);
            differences.add(new Difference(text, line == 0 ? alpsFile : alpsFile + ':' + line, code));
        }

        private String code(String uri, Method method) {
            var handler = registry.get(uri).handler(method);

            return handler.getDeclaringClass().getName() + '.' + handler.getName();
        }
    }
}
