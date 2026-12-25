package bear.resource.cache;

import bear.resource.AppUri;
import bear.resource.BodyValues;
import bear.resource.Embed;
import bear.resource.LinkException;
import bear.resource.LinkTemplate;
import bear.resource.Method;
import bear.resource.ParameterConverter;
import bear.resource.ResourceRegistry;
import bear.resource.UploadedFile;
import java.lang.reflect.Executable;
import java.lang.reflect.Parameter;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.BeanUtils;
import org.springframework.cache.Cache;
import org.springframework.core.Ordered;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * The states of the {@link Cacheable} resources, in a {@link Cache} of Spring.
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
    private final Cache cache;
    private final ParameterConverter converter;
    private final Map<String, Target> targets = new HashMap<>();

    /** The resources whose headers become those of an answer that has other embeds, which their ETag does not cover. */
    private final Set<String> withoutEtag;

    /**
     * A resource that is kept.
     *
     * @param purgedBy the sets of parameters a write names it by: each is a tag of every state. The empty one is all states
     */
    private record Target(Map<String, Parameter> parameters, Set<Set<String>> purgedBy) {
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
                var target = new Target(parameters(entry.handler(Method.GET)), new HashSet<>());
                target.purgedBy.add(Set.of());
                target.purgedBy.add(new TreeSet<>(target.parameters.keySet()));
                targets.put(entry.uri(), target);
            }
        }

        for (var entry : registry.entries()) {
            entry.handlers().forEach((method, handler) -> {
                if (method != Method.GET) {
                    addPurges(entry.uri(), handler);
                }
            });
        }

        withoutEtag = selfOfMore(registry);
    }

    private static Set<String> selfOfMore(ResourceRegistry registry) {
        var found = new HashSet<String>();
        for (var entry : registry.entries()) {
            if (entry.handlers().containsKey(Method.GET) && entry.embeds(Method.GET).size() > 1) {
                var self = self(entry);
                while (self != null && found.add(self)) {
                    self = self(registry.get(self));
                }
            }
        }

        return found;
    }

    private static @Nullable String self(ResourceRegistry.Entry entry) {
        return entry.embeds(Method.GET).stream()
                .filter(embed -> embed.rel().equals(Embed.SELF))
                .map(embed -> LinkTemplate.parse(embed.src()).base())
                .findFirst().orElse(null);
    }

    private static boolean isCacheable(ResourceRegistry.Entry entry) {
        // A resource has a method, and all of them are of one class
        var type = entry.handlers().values().stream().findFirst().map(java.lang.reflect.Method::getDeclaringClass);
        if (type.isEmpty() || !type.get().isAnnotationPresent(Cacheable.class)) {
            return false;
        }

        if (!entry.handlers().containsKey(Method.GET)) {
            throw new LinkException(entry.uri() + " is @Cacheable and has no onGet");
        }

        return true;
    }

    private void addPurges(String uri, java.lang.reflect.Method handler) {
        var self = targets.get(uri);
        if (self != null) {
            var names = new TreeSet<>(parameters(handler).keySet());
            names.retainAll(self.parameters.keySet());
            self.purgedBy.add(names);
        }

        for (var purge : handler.getAnnotationsByType(Purge.class)) {
            var template = LinkTemplate.parse(purge.uri());
            var target = targets.get(template.base());
            if (target == null || !target.parameters.keySet().containsAll(template.names())) {
                throw new LinkException("%s purges %s: %s".formatted(handler, purge.uri(),
                        target == null ? "no such @Cacheable resource" : "it has only the parameters " + target.parameters.keySet()));
            }

            target.purgedBy.add(new TreeSet<>(template.names()));
        }
    }

    /**
     * Drops the states of a {@link Cacheable} resource, and those that depend on them, for a write that is not a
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
        // Unlike evict(), at once
        tags.forEach(cache::evictIfPresent);
    }

    /** The tag of the states that have these values. When no state has such a tag, the tag of all states. */
    String tag(String base, Map<String, ?> values) {
        var target = targets.get(base);
        if (target == null) {
            throw new LinkException("No @Cacheable resource " + base);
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

        return "tag:" + new TreeSet<>(names) + new AppUri(base, values, List.of());
    }

    boolean keeps(String base) {
        return targets.containsKey(base);
    }

    /** Whether the client requests it to embed it. */
    boolean isFilled(AppUri uri) {
        return registry.get(uri.base()).isFilled(Method.GET, uri);
    }

    boolean hasEtag(String base) {
        return !withoutEtag.contains(base);
    }

    Key key(String base, Map<String, Object> arguments) {
        var query = new TreeMap<String, Object>();
        // An empty list has no text in a URI, and is not the same as a parameter that was not sent
        var empty = new TreeSet<String>();
        arguments.forEach((name, value) -> {
            if (!BeanUtils.isSimpleValueType(value.getClass()) && !(value instanceof Collection<?>)) {
                throw new IllegalStateException("%s is @Cacheable, but its parameter %s is a %s, which is not a value of a URI"
                        .formatted(base, name, value.getClass().getName()));
            }

            query.put(name, value instanceof Collection<?> ? value : value.toString());
            if (value instanceof Collection<?> list && list.isEmpty()) {
                empty.add(name);
            }
        });
        var tags = new TreeSet<String>();
        for (var names : targets.get(base).purgedBy) {
            tags.add(tag(base, names, query));
        }

        return new Key("state:" + new AppUri(base, query, List.of()) + (empty.isEmpty() ? "" : "#empty=" + empty), tags);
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

    /** The versions of the tags now, made for those that have none. To be taken before the state is read. */
    Map<String, String> versions(Key key) {
        var versions = new HashMap<String, String>();
        for (var tag : key.tags()) {
            var version = cache.get(tag, String.class);
            if (version == null) {
                version = UUID.randomUUID().toString();
                var made = cache.putIfAbsent(tag, version);
                if (made != null && made.get() instanceof String other) {
                    version = other;
                }
            }

            versions.put(tag, version);
        }

        return versions;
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
