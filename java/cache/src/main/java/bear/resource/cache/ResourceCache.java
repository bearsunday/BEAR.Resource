package bear.resource.cache;

import bear.resource.AppUri;
import bear.resource.BodyValues;
import bear.resource.Default;
import bear.resource.LinkException;
import bear.resource.LinkTemplate;
import bear.resource.Method;
import bear.resource.ParameterConverter;
import bear.resource.ResourceRegistry;
import bear.resource.UploadedFile;
import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Executable;
import java.lang.reflect.Parameter;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.BeanUtils;
import org.springframework.cache.Cache;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.support.NoOpCache;
import org.springframework.core.Ordered;
import org.springframework.core.ResolvableType;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * The states of the {@link CacheableResource} resources, in a {@link Cache} of Spring.
 *
 * <p>A cache of Spring cannot find entries by tag, so each tag has a version, a random text in the same cache. A state
 * is kept with the versions its tags had <em>before</em> it was read, and is used only while they are the same. To
 * purge a tag is to drop its version; the next read makes a new one. So a state that was read before a write and kept
 * after the purge has the old version and is never used. A version the cache itself dropped, for its size or age,
 * makes a state unused, never stale.
 */
public final class ResourceCache {
    /** The name of the cache in the {@code CacheManager}. */
    public static final String CACHE = "bear-resource";

    /** Inside the checks of Spring Security, outside the transaction of the method. */
    public static final int ORDER = Ordered.LOWEST_PRECEDENCE - 100;

    private final ResourceRegistry registry;
    /** The tag of every purge: of no state, but of the time a state is being read. */
    private static final String PURGES = "purges";
    private static final String TAG = "tag:";
    /** How the tags of all states of a resource begin: with no names. */
    private static final String ALL = TAG + "[]";

    private final Cache cache;
    private final ParameterConverter converter;
    private final Map<String, Target> targets = new HashMap<>();

    /**
     * A resource that writes purge.
     *
     * @param kept false for one that is not kept, and that a kept one depends on
     * @param purgedBy the sets of parameters a write names it by: each is a tag of every state. The empty one is all states
     */
    private record Target(boolean kept, Map<String, Parameter> parameters, Set<Set<String>> purgedBy) {
    }

    /** @param tags what purges the state */
    record Key(String uri, Set<String> tags) {
    }

    ResourceCache(ResourceRegistry registry, ParameterConverter converter, Cache cache) {
        this.registry = registry;
        this.cache = cache;
        this.converter = converter;
        for (var entry : registry.entries()) {
            if (isCacheable(entry)) {
                addTarget(entry, true);
            }
        }

        addDependedOn(registry);

        for (var entry : registry.entries()) {
            entry.handlers().forEach((method, handler) -> {
                if (method != Method.GET) {
                    addPurges(entry.uri(), handler);
                }

                for (var depends : handler.getAnnotationsByType(DependsOnResource.class)) {
                    if (method != Method.GET || !keeps(entry.uri())) {
                        throw new LinkException(handler + " is not the onGet of a @CacheableResource, and has a @DependsOnResource");
                    }

                    target(handler, LinkTemplate.parse(depends.uri()));
                }
            });
        }
    }

    private void addTarget(ResourceRegistry.Entry entry, boolean kept) {
        requireValues(entry.uri(), parameters(entry.handler(Method.GET)).values(), new HashSet<>());
        var target = new Target(kept, parameters(entry.handler(Method.GET)), new HashSet<>());
        target.purgedBy.add(Set.of());
        target.purgedBy.add(new TreeSet<>(target.parameters.keySet()));
        targets.put(entry.uri(), target);
    }

    /**
     * The state is kept by the texts of its parameters. That of a class of its own may be the same for two values.
     *
     * @param rows the rows that have been looked at: a row may have a list of its own kind
     */
    private static void requireValues(String uri, Collection<Parameter> parameters, Set<Class<?>> rows) {
        for (var parameter : parameters) {
            var type = ResolvableType.forType(parameter.getParameterizedType());
            var value = type.toClass() == List.class ? type.getGeneric().toClass() : type.toClass();
            if (value.isRecord() && type.toClass() == List.class) {
                if (rows.add(value)) {
                    requireValues(uri, parameters(constructor(value)).values(), rows);
                }
            } else if (!BeanUtils.isSimpleValueType(value)) {
                throw new LinkException("%s is kept by its parameters, and the text of its %s, a %s, may not tell two values apart. Take a String, and make the %s of it in onGet"
                        .formatted(uri, parameter.getName(), value.getSimpleName(), value.getSimpleName()));
            }
        }
    }

    /** What is not kept, and is depended on. Every write there is to it has to say that it purges it: nothing else does. */
    private void addDependedOn(ResourceRegistry registry) {
        var depended = handlers(registry).flatMap(handler -> Arrays.stream(handler.getAnnotationsByType(DependsOnResource.class)))
                .map(depends -> LinkTemplate.parse(depends.uri()).base()).collect(Collectors.toSet());
        for (var entry : registry.entries()) {
            if (targets.containsKey(entry.uri()) || !depended.contains(entry.uri()) || !entry.handlers().containsKey(Method.GET)) {
                continue;
            }

            var silent = entry.handlers().entrySet().stream()
                    .filter(handler -> handler.getKey() != Method.GET && !purges(handler.getValue(), entry.uri()))
                    .map(handler -> handler.getKey() + " " + entry.uri()).sorted().toList();
            if (!silent.isEmpty() || handlers(registry).noneMatch(handler -> purges(handler, entry.uri()))) {
                throw new LinkException("A @DependsOnResource names %s, which is no @CacheableResource, and %s. Give it a @CacheableResource, or a @Purge of it to what writes it"
                        .formatted(entry.uri(), silent.isEmpty() ? "no write has a @Purge of it" : silent + " has no @Purge of it"));
            }

            addTarget(entry, false);
        }
    }

    private static Stream<java.lang.reflect.Method> handlers(ResourceRegistry registry) {
        return registry.entries().stream().flatMap(entry -> entry.handlers().values().stream());
    }

    private static boolean purges(java.lang.reflect.Method handler, String base) {
        return !handler.getName().equals(Method.GET.handlerName())
                && Arrays.stream(handler.getAnnotationsByType(Purge.class)).anyMatch(purge -> LinkTemplate.parse(purge.uri()).base().equals(base));
    }

    private static boolean isCacheable(ResourceRegistry.Entry entry) {
        // A resource has a method, and all of them are of one class
        var type = entry.handlers().values().stream().findFirst().map(java.lang.reflect.Method::getDeclaringClass);
        if (Stream.concat(type.stream(), entry.handlers().values().stream()).anyMatch(ResourceCache::isCacheableOfSpring)) {
            throw new LinkException(entry.uri() + " has the @Cacheable of Spring, which no write purges. Use @CacheableResource");
        }

        if (type.isEmpty() || !type.get().isAnnotationPresent(CacheableResource.class)) {
            return false;
        }

        if (!entry.handlers().containsKey(Method.GET)) {
            throw new LinkException(entry.uri() + " is @CacheableResource and has no onGet");
        }

        return true;
    }

    private static boolean isCacheableOfSpring(AnnotatedElement element) {
        return AnnotatedElementUtils.hasAnnotation(element, Cacheable.class);
    }

    private void addPurges(String uri, java.lang.reflect.Method handler) {
        var self = targets.get(uri);
        if (self != null && self.kept) {
            var names = new TreeSet<>(parameters(handler).keySet());
            names.retainAll(self.parameters.keySet());
            self.purgedBy.add(names);
        }

        for (var purge : handler.getAnnotationsByType(Purge.class)) {
            var template = LinkTemplate.parse(purge.uri());
            target(handler, template).purgedBy.add(new TreeSet<>(template.names()));
        }
    }

    private Target target(java.lang.reflect.Method handler, LinkTemplate template) {
        var target = targets.get(template.base());
        if (target == null || !target.parameters.keySet().containsAll(template.names())) {
            throw new LinkException("%s names %s %s: %s".formatted(handler, template.base(), template.names(),
                    target == null ? "no such @CacheableResource" : "it has only the parameters " + target.parameters.keySet()));
        }

        return target;
    }

    /**
     * Drops the states of a {@link CacheableResource} resource, and those that depend on them, for a write that is not a
     * resource method or that knows only as it runs what it changes. In a transaction, after it commits.
     *
     * @param uri a parameter that is not named is any value
     */
    public void purge(String uri) {
        var parsed = AppUri.parse(uri);
        purge(Set.of(tag(parsed.base(), parsed.query())));
    }

    void purge(Set<String> tags) {
        if (tags.isEmpty()) {
            return;
        }

        if (!TransactionSynchronizationManager.isActualTransactionActive() || !TransactionSynchronizationManager.isSynchronizationActive()) {
            drop(tags);

            return;
        }

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                // Also when it is unknown whether it committed. A cache manager that waits for a commit waits no more here
                if (status != STATUS_ROLLED_BACK) {
                    drop(tags);
                }
            }
        });
    }

    private void drop(Set<String> tags) {
        // First, so that who sees the version of a tag that was made after this also sees that there was a purge.
        // Unlike evict(), at once
        cache.evictIfPresent(PURGES);
        tags.forEach(cache::evictIfPresent);
    }

    /** The tag of the states that have these values. When no state has such a tag, the tag of all states. */
    String tag(String base, Map<String, ?> values) {
        var target = targets.get(base);
        if (target == null) {
            throw new LinkException("No @CacheableResource " + base);
        }

        var query = new TreeMap<String, Object>();
        for (var value : values.entrySet()) {
            var parameter = target.parameters.get(value.getKey());
            if (parameter == null || parameter.getType() == List.class || value.getValue() instanceof Collection<?>) {
                continue;
            }

            try {
                // As onGet gets it: 01 is 1
                query.put(value.getKey(), String.valueOf(converter.convert(value.getValue().toString(), parameter.getType(), parameter)));
            } catch (RuntimeException e) {
                return tag(base, Set.of(), Map.of());
            }
        }

        return target.purgedBy.contains(query.keySet()) ? tag(base, query.keySet(), query) : tag(base, Set.of(), Map.of());
    }

    private static String tag(String base, Set<String> names, Map<String, Object> query) {
        var values = new TreeMap<>(query);
        values.keySet().retainAll(names);

        return TAG + new TreeSet<>(names) + new AppUri(base, values, List.of());
    }

    /** Whether the cache is one that keeps nothing, which turns this off, as {@code spring.cache.type=none} does. */
    boolean isOff() {
        return cache instanceof NoOpCache;
    }

    boolean keeps(String base) {
        var target = targets.get(base);

        return target != null && target.kept;
    }

    /** Whether the client requests it to embed it. */
    boolean isFilled(AppUri uri) {
        return registry.get(uri.base()).isFilled(Method.GET, uri);
    }

    /** The tags of the state that a request with these values gives. */
    Set<String> tagsOfState(String base, Map<String, Object> query) {
        var arguments = new HashMap<String, Object>();
        targets.get(base).parameters.forEach((name, parameter) -> {
            var value = query.get(name);
            var otherwise = parameter.getAnnotation(Default.class);
            if (value == null && otherwise != null) {
                value = parameter.getType() == List.class ? List.of(otherwise.value()) : otherwise.value()[0];
            }

            if (value instanceof String text && parameter.getType() != List.class) {
                arguments.put(name, converter.convert(text, parameter.getType(), parameter));
            } else if (value != null) {
                // No purge names the values of a list, so they need no conversion
                arguments.put(name, value);
            }
        });

        return key(base, arguments).tags();
    }

    Key key(String base, Map<String, Object> arguments) {
        var query = new TreeMap<String, Object>();
        // An empty list has no text in a URI, and is not the same as a parameter that was not sent
        var empty = new TreeSet<String>();
        arguments.forEach((name, value) -> {
            query.put(name, value instanceof Collection<?> ? value : value.toString());
            if (value instanceof Collection<?> list && list.isEmpty()) {
                empty.add(name);
            } else if (value instanceof Collection<?> list && list.iterator().next() instanceof Record) {
                // The same goes for a list in a row, and for a row without any value
                empty.addAll(emptyPlaces(name, list));
            }
        });
        var tags = new TreeSet<String>();
        for (var names : targets.get(base).purgedBy) {
            tags.add(tag(base, names, query));
        }

        return new Key("state:" + new AppUri(base, query, List.of()) + (empty.isEmpty() ? "" : "#empty=" + empty), tags);
    }

    private static List<String> emptyPlaces(String name, Collection<?> rows) {
        var empty = new ArrayList<String>();
        var number = 0;
        for (var row : rows) {
            var place = name + '.' + number++;
            var columns = BodyValues.of(row);
            if (columns.values().stream().allMatch(Objects::isNull)) {
                empty.add(place);
            }

            columns.forEach((column, value) -> {
                if (value instanceof Collection<?> list) {
                    empty.addAll(list.isEmpty() ? List.of(place + '.' + column) : emptyPlaces(place + '.' + column, list));
                }
            });
        }

        return empty;
    }

    @Nullable Entry find(Key key) {
        var entry = cache.get(key.uri(), Entry.class);
        if (entry == null) {
            return null;
        }

        for (var version : entry.versions().entrySet()) {
            if (!version.getValue().equals(cache.get(version.getKey(), String.class))) {
                return null;
            }
        }

        return entry;
    }

    void keep(Key key, Entry entry) {
        cache.put(key.uri(), entry);
    }

    /**
     * Makes the reading depend on the versions the tags have now, made for those that have none. To be called before what
     * they are of is read.
     */
    void dependOn(Set<String> tags, Reading reading) {
        for (var tag : tags) {
            reading.dependOn(tag, version(tag, () -> {
                // There is one of all states for each resource, which every reader would miss
                if (!tag.startsWith(ALL)) {
                    reading.hasMade(tag);
                }
            }));
        }
    }

    /** Drops versions that no kept state needs. A state that has one of them all the same is not used, as after a purge. */
    void forget(Set<String> tags) {
        tags.forEach(cache::evictIfPresent);
    }

    /** Two calls that give the same had no purge between them. */
    String purges() {
        return version(PURGES, () -> { });
    }

    private String version(String tag, Runnable made) {
        var version = cache.get(tag, String.class);
        if (version != null) {
            return version;
        }

        version = UUID.randomUUID().toString();
        var other = cache.putIfAbsent(tag, version);
        if (other == null) {
            made.run();
        }

        return other != null && other.get() instanceof String there ? there : version;
    }

    /** The arguments by the names a request gives them. */
    static Map<String, Object> arguments(Executable handler, @Nullable Object[] arguments) {
        var values = new LinkedHashMap<String, Object>();
        var parameters = handler.getParameters();
        for (var i = 0; i < parameters.length; i++) {
            add(parameters[i].getName(), arguments[i], values);
        }

        return values;
    }

    private static void add(String name, @Nullable Object value, Map<String, Object> values) {
        if (value instanceof Record input && !(value instanceof UploadedFile)) {
            BodyValues.of(input).forEach((component, field) -> add(component, field, values));
        } else if (value != null) {
            values.put(name, value);
        }
    }

    private static Map<String, Parameter> parameters(Executable handler) {
        var parameters = new LinkedHashMap<String, Parameter>();
        for (var parameter : handler.getParameters()) {
            if (parameter.getType().isRecord() && parameter.getType() != UploadedFile.class) {
                // The same constructor the client calls
                parameters.putAll(parameters(constructor(parameter.getType())));
            } else {
                parameters.put(parameter.getName(), parameter);
            }
        }

        return parameters;
    }

    private static Executable constructor(Class<?> type) {
        try {
            return type.getDeclaredConstructor(
                    Arrays.stream(type.getRecordComponents()).map(RecordComponent::getType).toArray(Class<?>[]::new));
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }
}
