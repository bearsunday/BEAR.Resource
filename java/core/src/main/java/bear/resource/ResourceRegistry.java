package bear.resource;

import java.lang.reflect.Executable;
import java.lang.reflect.Modifier;
import java.lang.reflect.Parameter;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/** The resources of an application, by URI. */
public final class ResourceRegistry {
    private final Map<String, Entry> entries = new TreeMap<>();
    private final Map<Class<?>, Loader> loaders = new HashMap<>();

    /**
     * A resource and the Java methods that answer it.
     *
     * @param instance the object to call, which may be a proxy of the class the methods are read from
     */
    public record Entry(String uri, Supplier<?> instance, Map<Method, java.lang.reflect.Method> handlers) {
        public java.lang.reflect.Method handler(Method method) {
            var handler = handlers.get(method);
            if (handler == null) {
                // The method of an HTTP request is known before: only the program asks for one that is not there
                throw new ResourceException(500, uri + " does not take " + method);
            }

            return handler;
        }

        /** The names a request gives the parameters of the method by. */
        public Set<String> parameters(Method method) {
            return Set.copyOf(Arguments.names(handler(method)));
        }

        /** Whether the request gives every parameter the method requires. An embed that does not is not requested. */
        public boolean isFilled(Method method, AppUri uri) {
            return Arguments.given(handler(method), uri.query()).keySet().containsAll(Arguments.required(handler(method)));
        }

        /** The body of a GET that has nothing: an empty list when it is a List. */
        @Nullable Object none() {
            return handler(Method.GET).getGenericReturnType() instanceof ParameterizedType type ? Loader.none(type.getActualTypeArguments()[0]) : null;
        }

        /** What a request fills: the parameters of the method, with the components of a record in the place of the record. */
        public List<Parameter> inputs(Method method) {
            return Arguments.inputs(handler(method));
        }

        /** The names a request has to give: what is neither {@code @Nullable} nor has a {@link Default}. */
        public Set<String> required(Method method) {
            return Set.copyOf(Arguments.required(handler(method)));
        }

        public List<Link> links(Method method) {
            return List.of(handler(method).getAnnotationsByType(Link.class));
        }

        public List<Embed> embeds(Method method) {
            return List.of(handler(method).getAnnotationsByType(Embed.class));
        }
    }

    public void register(Class<?> type, Supplier<?> instance) {
        var name = type.getAnnotation(ResourceUri.class);
        if (name == null) {
            throw new IllegalArgumentException(type + " has no @ResourceUri");
        }

        if (name.value().contains("{")) {
            throw new IllegalArgumentException(type.getName() + " is " + name.value()
                    + ". A resource has one path, and its values are parameters: app://self/article?id=1 is app://self/article with onGet(int id)");
        }

        var handlers = new EnumMap<Method, java.lang.reflect.Method>(Method.class);
        for (var method : Method.values()) {
            for (var candidate : type.getDeclaredMethods()) {
                if (!candidate.getName().equals(method.handlerName()) || candidate.isBridge() || candidate.isSynthetic()) {
                    continue;
                }

                if (candidate.getReturnType() != Resource.class || handlers.containsKey(method)) {
                    throw new IllegalArgumentException(type.getName() + " needs one " + candidate.getName() + "() that returns Resource");
                }

                // A proxy cannot override it, so @Transactional, @PreAuthorize and @JsonSchema would do nothing
                if ((candidate.getModifiers() & (Modifier.PRIVATE | Modifier.FINAL | Modifier.STATIC)) != 0) {
                    throw new IllegalArgumentException(type.getName() + "." + candidate.getName() + "() must not be private, final or static");
                }

                requireNames(candidate);
                var reason = Arguments.reasonBroken(candidate);
                if (!reason.isEmpty()) {
                    throw new IllegalArgumentException(type.getName() + "." + candidate.getName() + "(): " + reason);
                }

                candidate.setAccessible(true);
                handlers.put(method, candidate);
            }
        }

        requireOwn(type, handlers);

        var uri = AppUri.parse(name.value()).base();
        if (entries.putIfAbsent(uri, new Entry(uri, instance, handlers)) != null) {
            throw new IllegalArgumentException("Two classes are the resource " + uri);
        }
    }

    /** What it inherits would be a 405, and a class without a method a 500 at its first request. */
    private static void requireOwn(Class<?> type, Map<Method, java.lang.reflect.Method> handlers) {
        for (var method : Method.values()) {
            if (!handlers.containsKey(method) && inherits(type, method)) {
                throw new IllegalArgumentException(type.getName() + " inherits " + method.handlerName()
                        + "(), which is not read: a class shows all that its URI answers. Write it here, and call the other from it");
            }
        }

        if (handlers.isEmpty()) {
            throw new IllegalArgumentException(type.getName() + " has none of "
                    + Arrays.stream(Method.values()).map(Method::handlerName).toList() + ", only "
                    + Arrays.stream(type.getDeclaredMethods()).filter(method -> !method.isSynthetic()).map(java.lang.reflect.Method::getName).sorted().toList());
        }
    }

    private static boolean inherits(Class<?> type, Method method) {
        var inherited = new ArrayList<>(Arrays.asList(type.getMethods()));
        for (var parent = type.getSuperclass(); parent != null; parent = parent.getSuperclass()) {
            inherited.addAll(Arrays.asList(parent.getDeclaredMethods()));
        }

        return inherited.stream().anyMatch(candidate -> candidate.getName().equals(method.handlerName()) && candidate.getReturnType() == Resource.class);
    }

    /** Without the names a request could fill no parameter. Spring Boot sets the option; another build has to. */
    private static void requireNames(Executable handler) {
        for (var parameter : handler.getParameters()) {
            if (!parameter.isNamePresent()) {
                throw new IllegalArgumentException(handler.getDeclaringClass().getName() + " has no parameter names; compile it with javac -parameters");
            }

            if (parameter.getType().isRecord() && parameter.getType() != UploadedFile.class) {
                requireNames(Arguments.constructor(parameter.getType()));
            }
        }
    }

    /** @param type the class or the interface the links name */
    public <L extends DataLoader<?, ?>> void registerLoader(Class<L> type, Supplier<? extends L> instance) {
        if (loaders.putIfAbsent(type, new Loader(type, instance)) != null) {
            throw new IllegalArgumentException(type.getName() + " is registered twice");
        }
    }

    /** The loaders the links name, which have to be registered. */
    @SuppressWarnings("rawtypes")
    public Set<Class<? extends DataLoader>> loadersOfLinks() {
        return entries.values().stream()
                .flatMap(entry -> entry.handlers().keySet().stream().flatMap(method -> entry.links(method).stream()))
                .map(Link::loader)
                .filter(loader -> loader != DataLoader.class)
                .collect(Collectors.toUnmodifiableSet());
    }

    Loader loader(Class<?> type) {
        var loader = loaders.get(type);
        if (loader == null) {
            throw new LinkException("No loader " + type.getName());
        }

        return loader;
    }

    public Entry get(String base) {
        var entry = entries.get(base);
        if (entry == null) {
            throw new ResourceException(500, "No resource " + base);
        }

        return entry;
    }

    public Collection<Entry> entries() {
        return List.copyOf(entries.values());
    }

    /**
     * Checks that every link and embed names a resource, a method it takes and parameters that method has, and that
     * the loader of a link takes the same parameters.
     *
     * <p>A URI is text to the compiler; this finds the broken ones before the first request. What may have been
     * forgotten, but works, is a warning in the log.
     */
    public void verifyLinks() {
        var broken = new ArrayList<String>();
        for (var entry : entries.values()) {
            for (var method : entry.handlers().keySet()) {
                var rels = new HashSet<String>();
                for (var link : entry.links(method)) {
                    if (!rels.add(link.rel())) {
                        broken.add("%s %s declares rel:%s twice".formatted(method, entry.uri(), link.rel()));
                    }

                    var reason = reasonBroken(link.method(), link.href());
                    if (reason.isEmpty()) {
                        reason = reasonListBroken(LinkTemplate.parse(link.href()), bodyLists(entry.handler(method)));
                    }

                    if (!link.crawl().isEmpty() && link.method() != Method.GET) {
                        reason = "a crawl follows only GET links";
                    }

                    if (reason.isEmpty() && link.loader() != DataLoader.class) {
                        reason = reasonLoaderBroken(link);
                    }

                    if (!reason.isEmpty()) {
                        broken.add("%s %s rel:%s -> %s %s: %s".formatted(method, entry.uri(), link.rel(), link.method(), link.href(), reason));
                    }
                }

                for (var embed : entry.embeds(method)) {
                    var reason = reasonBroken(entry, method, embed);
                    if (!reason.isEmpty()) {
                        broken.add("%s %s embed:%s -> %s: %s".formatted(method, entry.uri(), embed.rel(), embed.src(), reason));
                    }
                }
            }
        }

        for (var uri : entries.keySet()) {
            if (embedsItself(uri, uri, new HashSet<>())) {
                broken.add("GET " + uri + " embeds itself");
            }
        }

        if (!broken.isEmpty()) {
            throw new LinkException("Broken links:\n  " + String.join("\n  ", broken));
        }

        var log = System.getLogger(ResourceRegistry.class.getName());
        doubtfulLinks().forEach(link -> log.log(System.Logger.Level.WARNING, link));
    }

    /**
     * The links and embeds that may have forgotten a parameter: where they lead takes a name that is there, and they do
     * not say it. It can be meant, so nothing stops for it.
     *
     * <p>Not told, as they are mostly meant: the fields of a PUT, which its form gives; a parameter with a {@link Default},
     * such as the page; and a link to the resource itself, which is there to ask it for something else.
     */
    List<String> doubtfulLinks() {
        var doubtful = new ArrayList<String>();
        for (var entry : entries.values()) {
            for (var method : entry.handlers().keySet()) {
                var body = names(rowOrBody(entry.handler(method)));
                for (var link : entry.links(method)) {
                    var template = LinkTemplate.parse(link.href());
                    var left = link.method() == Method.PUT || template.base().equals(entry.uri())
                            ? List.of() : leftOut(link.method(), template, body);
                    if (!left.isEmpty()) {
                        doubtful.add("%s %s rel:%s -> %s %s leaves out %s, which the body has"
                                .formatted(method, entry.uri(), link.rel(), link.method(), link.href(), left));
                    }
                }

                var values = names(body(entry.handler(method)));
                values.addAll(entry.parameters(method));
                for (var embed : entry.embeds(method)) {
                    var left = leftOut(Method.GET, LinkTemplate.parse(embed.src()), values);
                    if (!left.isEmpty()) {
                        doubtful.add("%s %s embed:%s -> %s leaves out %s, which the parameters or the body have"
                                .formatted(method, entry.uri(), embed.rel(), embed.src(), left));
                    }
                }
            }
        }

        return doubtful;
    }

    private List<String> leftOut(Method method, LinkTemplate template, Set<String> values) {
        return entries.get(template.base()).inputs(method).stream()
                .filter(parameter -> !parameter.isAnnotationPresent(Default.class)).map(Parameter::getName)
                .filter(name -> values.contains(name) && !template.names().contains(name)).toList();
    }

    private static Set<String> names(@Nullable Class<?> body) {
        return body == null ? new HashSet<>()
                : Arrays.stream(body.getRecordComponents()).map(RecordComponent::getName).collect(Collectors.toCollection(HashSet::new));
    }

    /** Unlike a link, nobody can supply what an embed leaves out. */
    private String reasonBroken(Entry entry, Method method, Embed embed) {
        if (embed.rel().equals(Embed.SELF)
                && !(entry.handler(method).getGenericReturnType() instanceof ParameterizedType type && type.getActualTypeArguments()[0] == Void.class)) {
            return "its state takes the place of the body of the method, which has to return Resource<Void>";
        }

        var reason = reasonBroken(Method.GET, embed.src());
        if (!reason.isEmpty()) {
            return reason;
        }

        var template = LinkTemplate.parse(embed.src());
        var left = Arguments.required(entries.get(template.base()).handler(Method.GET)).stream()
                .filter(name -> !template.names().contains(name)).toList();
        if (!left.isEmpty()) {
            return "it needs the parameter " + left;
        }

        var lists = bodyLists(entry.handler(method));
        lists.removeAll(entry.parameters(method));
        lists.addAll(Arguments.lists(entry.handler(method)));
        reason = reasonListBroken(template, lists);
        if (!reason.isEmpty()) {
            return reason;
        }

        var body = body(entry.handler(method));
        if (body == null) {
            var ofRows = template.variables().values().stream().filter(name -> !entry.parameters(method).contains(name)).toList();

            return ofRows.isEmpty() || !isList(entry.handler(method)) ? "" : "the parameters have no " + ofRows
                    + ", and the body is a list: an embed is of the whole answer. For each row, declare @Link(crawl = \"...\")";
        }

        var values = names(body);
        values.addAll(entry.parameters(method));
        var unknown = template.variables().values().stream().filter(name -> !values.contains(name)).toList();

        return unknown.isEmpty() ? "" : "neither the parameters nor the body has " + unknown;
    }

    /** The body a method declares, when it is a record, whose names are known. */
    private static @Nullable Class<?> body(java.lang.reflect.Method handler) {
        return handler.getGenericReturnType() instanceof ParameterizedType type
                && type.getActualTypeArguments()[0] instanceof Class<?> body && body.isRecord() ? body : null;
    }

    private static boolean isList(java.lang.reflect.Method handler) {
        return handler.getGenericReturnType() instanceof ParameterizedType resource
                && resource.getActualTypeArguments()[0] instanceof ParameterizedType rows
                && rows.getRawType() instanceof Class<?> type && Collection.class.isAssignableFrom(type);
    }

    /** The record a body is, or the rows of it are, as far as its type says. */
    private static @Nullable Class<?> rowOrBody(java.lang.reflect.Method handler) {
        var type = handler.getGenericReturnType() instanceof ParameterizedType resource ? resource.getActualTypeArguments()[0] : null;
        if (type instanceof ParameterizedType rows && rows.getRawType() == List.class) {
            type = rows.getActualTypeArguments()[0];
        }

        return type instanceof Class<?> body && body.isRecord() ? body : null;
    }

    /** The names of the lists in a body, or in the rows of one. */
    private static Set<String> bodyLists(java.lang.reflect.Method handler) {
        var body = rowOrBody(handler);

        return body == null ? new HashSet<>()
                : Arrays.stream(body.getRecordComponents()).filter(component -> Collection.class.isAssignableFrom(component.getType()))
                        .map(RecordComponent::getName).collect(Collectors.toCollection(HashSet::new));
    }

    private static String reasonListBroken(LinkTemplate template, Set<String> lists) {
        var unmarked = template.variables().entrySet().stream()
                .filter(variable -> lists.contains(variable.getValue()) && !template.lists().contains(variable.getKey()))
                .map(Map.Entry::getValue).toList();

        return unmarked.isEmpty() ? "" : "%s is a list, which only {?%s*} takes".formatted(unmarked, unmarked.getFirst());
    }

    private boolean embedsItself(String uri, String current, Set<String> seen) {
        var entry = entries.get(current);
        if (entry == null || !entry.handlers().containsKey(Method.GET) || !seen.add(current)) {
            return false;
        }

        return entry.embeds(Method.GET).stream().map(embed -> LinkTemplate.parse(embed.src()).base())
                .anyMatch(base -> base.equals(uri) || embedsItself(uri, base, seen));
    }

    private String reasonLoaderBroken(Link link) {
        if (link.crawl().isEmpty()) {
            return "a loader works only in a crawl";
        }

        return loaders.containsKey(link.loader())
                ? Loader.reasonBroken(link.loader(), LinkTemplate.parse(link.href()))
                : "no loader " + link.loader().getName() + " is registered";
    }

    private String reasonBroken(Method method, String href) {
        var template = LinkTemplate.parse(href);
        var target = entries.get(template.base());
        if (target == null) {
            return "no such resource";
        }

        var handler = target.handlers().get(method);
        if (handler == null) {
            return "it does not take the method";
        }

        var parameters = Arguments.names(handler);
        var unknown = template.names().stream().filter(name -> !parameters.contains(name)).toList();

        if (!unknown.isEmpty()) {
            return "it has no parameter " + unknown;
        }

        var lists = Arguments.lists(handler);
        for (var name : template.variables().keySet()) {
            if (template.lists().contains(name) && !lists.contains(name)) {
                return "its parameter " + name + " takes one value, not {?" + name + "*}";
            }

            // One value for a list is ?tags={tag}
            if (lists.contains(name) && !template.lists().contains(name) && template.variables().get(name).equals(name)) {
                return "its parameter " + name + " is a list: {?" + name + "*}";
            }
        }

        return "";
    }
}
