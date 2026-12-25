package bear.resource.cache;

import bear.resource.AppUri;
import bear.resource.BodyValues;
import bear.resource.Embed;
import bear.resource.LinkTemplate;
import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Answers {@code onGet} of a {@link Cacheable} resource with the kept state, and purges after the other methods. */
final class CacheInterceptor implements MethodInterceptor {
    private static final String CACHE_CONTROL = "private, no-cache";

    private final ObjectProvider<ResourceCache> caches;
    private final ObjectProvider<ResourceClient> clients;
    private final ThreadLocal<@Nullable Reading> current = new ThreadLocal<>();

    CacheInterceptor(ObjectProvider<ResourceCache> caches, ObjectProvider<ResourceClient> clients) {
        this.caches = caches;
        this.clients = clients;
    }

    /** A state that is being read, and what it has been found to depend on. */
    private static final class Reading {
        private final Map<String, String> versions = new HashMap<>();
        private boolean shareable = true;
        private boolean complete = true;

        void dependOn(Map<String, String> others) {
            // The first version stays: when a tag was purged between two reads, the state is out of date
            others.forEach(versions::putIfAbsent);
        }

        void cannotShare() {
            shareable = false;
            complete = false;
        }
    }

    @Override
    public @Nullable Object invoke(MethodInvocation invocation) throws Throwable {
        var handler = invocation.getMethod();
        var base = AppUri.parse(handler.getDeclaringClass().getAnnotation(ResourceUri.class).value()).base();

        return handler.getName().equals(Method.GET.handlerName()) ? read(invocation, base) : write(invocation, base);
    }

    private @Nullable Object write(MethodInvocation invocation, String base) throws Throwable {
        var result = invocation.proceed();
        if (!(result instanceof Resource<?> resource) || resource.isError()) {
            return result;
        }

        var cache = caches.getObject();
        var arguments = ResourceCache.arguments(invocation.getMethod(), invocation.getArguments());
        var tags = new HashSet<String>();
        if (cache.keeps(base)) {
            tags.add(cache.tag(base, arguments));
        }

        var values = new HashMap<>(BodyValues.of(resource.content()));
        values.putAll(arguments);
        for (var purge : invocation.getMethod().getAnnotationsByType(Purge.class)) {
            addTags(cache, LinkTemplate.parse(purge.uri()), values, tags);
        }

        cache.purge(tags);

        return result;
    }

    private static void addTags(ResourceCache cache, LinkTemplate template, Map<String, Object> values, Set<String> tags) {
        for (var variable : template.variables().values()) {
            if (values.get(variable) instanceof Collection<?> list) {
                for (var value : list) {
                    if (value != null) {
                        var one = new HashMap<>(values);
                        one.put(variable, value);
                        addTags(cache, template, one, tags);
                    }
                }

                return;
            }
        }

        tags.add(cache.tag(template.base(), template.expand(values).query()));
    }

    private @Nullable Object read(MethodInvocation invocation, String base) throws Throwable {
        var outer = current.get();
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            // It may see its own writes, which nobody else may, or not see what has been committed since it began
            if (outer != null) {
                outer.cannotShare();
            }

            return invocation.proceed();
        }

        var cache = caches.getObject();
        var arguments = ResourceCache.arguments(invocation.getMethod(), invocation.getArguments());
        var key = cache.key(base, arguments);
        var kept = cache.find(key);
        if (kept != null) {
            if (outer != null) {
                outer.dependOn(kept.versions());
                outer.complete &= kept.complete();
            }

            return kept.resource();
        }

        var reading = new Reading();
        reading.dependOn(cache.versions(key));
        current.set(reading);
        try {
            var result = invocation.proceed();
            if (!(result instanceof Resource<?> resource) || resource.isError()) {
                reading.complete = false;

                return result;
            }

            if (!isForEveryone(resource)) {
                reading.cannotShare();
            }

            if (!reading.shareable) {
                return result;
            }

            // What is embedded is not in this state, so it only decides about the ETag
            readEmbeds(cache, invocation.getMethod().getAnnotationsByType(Embed.class), resource, arguments, reading);
            var entry = new Entry(resource.code(), headers(resource, reading.complete, cache.hasEtag(base)), resource.body(),
                    Map.copyOf(reading.versions), reading.complete);
            cache.keep(key, entry);
            reading.shareable = true;

            return entry.resource();
        } finally {
            if (outer == null) {
                current.remove();
            } else {
                current.set(outer);
                // Also of a refused request: a 404 that was embedded can become a 200
                outer.dependOn(reading.versions);
                outer.complete &= reading.complete;
                outer.shareable &= reading.shareable;
            }
        }
    }

    /** Requests the embeds before the client does, which then finds them kept: the ETag has to change when they do. */
    private void readEmbeds(ResourceCache cache, Embed[] embeds, Resource<?> resource, Map<String, Object> arguments, Reading reading) {
        if (resource.code() >= 300) {
            return;
        }

        var values = new HashMap<>(BodyValues.of(resource.content()));
        values.putAll(arguments);
        for (var embed : embeds) {
            var template = LinkTemplate.parse(embed.src());
            if (cache.keeps(template.base())) {
                clients.getObject().request(Method.GET, template.base(), template.expand(values).query());
            } else {
                reading.complete = false;
            }
        }
    }

    private static Map<String, String> headers(Resource<?> resource, boolean complete, boolean hasEtag) {
        var headers = new TreeMap<String, String>(String.CASE_INSENSITIVE_ORDER);
        headers.putAll(resource.headers());
        headers.putIfAbsent(HttpHeaders.CACHE_CONTROL, CACHE_CONTROL);
        if (complete && hasEtag) {
            // Not a hash of the body: a state that comes back must not make an answer in between valid again
            headers.put(HttpHeaders.ETAG, '"' + UUID.randomUUID().toString() + '"');
            headers.put(HttpHeaders.LAST_MODIFIED, DateTimeFormatter.RFC_1123_DATE_TIME.format(Instant.now().atOffset(ZoneOffset.UTC)));
        }

        return Map.copyOf(headers);
    }

    private static boolean isForEveryone(Resource<?> resource) {
        var headers = new TreeMap<String, String>(String.CASE_INSENSITIVE_ORDER);
        headers.putAll(resource.headers());
        var control = headers.getOrDefault(HttpHeaders.CACHE_CONTROL, "").toLowerCase(Locale.ROOT);

        return List.of(HttpHeaders.SET_COOKIE, HttpHeaders.VARY).stream().noneMatch(headers::containsKey)
                && !control.contains("private") && !control.contains("no-store");
    }
}
