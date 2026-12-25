package bear.resource.cache;

import bear.resource.AppUri;
import bear.resource.BodyValues;
import bear.resource.Embed;
import bear.resource.LinkTemplate;
import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceObserver;
import bear.resource.ResourceRegistry;
import bear.resource.ResourceUri;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Answers {@code onGet} of a {@link CacheableResource} resource with the kept state, and purges after the other methods. */
final class CacheInterceptor implements MethodInterceptor {
    private static final String CACHE_CONTROL = "private, no-cache";

    private static final Log LOG = LogFactory.getLog(CacheInterceptor.class);

    private final Set<String> warned = ConcurrentHashMap.newKeySet();
    private final ObjectProvider<ResourceCache> caches;
    private final ObjectProvider<ResourceRegistry> registry;
    private final ObjectProvider<ResourceClient.Options> options;

    CacheInterceptor(
            ObjectProvider<ResourceCache> caches, ObjectProvider<ResourceRegistry> registry, ObjectProvider<ResourceClient.Options> options) {
        this.caches = caches;
        this.registry = registry;
        this.options = options;
    }

    @Override
    public @Nullable Object invoke(MethodInvocation invocation) throws Throwable {
        var handler = invocation.getMethod();
        var base = AppUri.parse(handler.getDeclaringClass().getAnnotation(ResourceUri.class).value()).base();

        return handler.getName().equals(Method.GET.handlerName()) ? read(invocation, base) : write(invocation, base);
    }

    private @Nullable Object write(MethodInvocation invocation, String base) throws Throwable {
        var result = invocation.proceed();
        if (!(result instanceof Resource<?> resource)) {
            return result;
        }

        // Also when it refuses: it may have written before, and to read a state once more is all that it costs
        var cache = caches.getObject();
        var arguments = ResourceCache.arguments(invocation.getMethod(), invocation.getArguments());
        var tags = new HashSet<String>();
        if (cache.keeps(base)) {
            tags.add(cache.tag(base, arguments));
        }

        var values = new HashMap<>(BodyValues.of(resource.content()));
        values.putAll(arguments);
        for (var purge : invocation.getMethod().getAnnotationsByType(Purge.class)) {
            for (var uri : expand(LinkTemplate.parse(purge.uri()), values)) {
                tags.add(cache.tag(uri.base(), uri.query()));
            }
        }

        cache.purge(tags);

        return result;
    }

    /** One URI, or one for each value of a list. */
    private static List<AppUri> expand(LinkTemplate template, Map<String, Object> values) {
        for (var variable : template.variables().values()) {
            if (values.get(variable) instanceof Collection<?> list) {
                return list.stream().filter(Objects::nonNull).flatMap(value -> {
                    var one = new HashMap<>(values);
                    one.put(variable, value);

                    return expand(template, one).stream();
                }).toList();
            }
        }

        return List.of(template.expand(values));
    }

    private @Nullable Object read(MethodInvocation invocation, String base) throws Throwable {
        var cache = caches.getObject();
        if (cache.isOff()) {
            return invocation.proceed();
        }

        var outer = Reading.current();
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            // It may see its own writes, which nobody else may, or not see what has been committed since it began
            if (outer != null) {
                outer.cannotShare();
            }

            return invocation.proceed();
        }

        var arguments = ResourceCache.arguments(invocation.getMethod(), invocation.getArguments());
        var key = cache.key(base, arguments);
        var kept = cache.find(key);
        if (kept != null) {
            if (outer != null) {
                outer.include(kept);
            }

            return kept.resource();
        }

        var reading = new Reading(declared(invocation.getMethod()));
        cache.dependOn(key.tags(), reading);
        var own = reading.versions().size();
        var purges = cache.purges();
        var onlyEmbedsMayNotBeShared = false;
        Entry keptNow = null;
        Reading.setCurrent(reading);
        try {
            var result = invocation.proceed();
            if (!(result instanceof Resource<?> resource) || resource.isError()) {
                reading.isIncomplete();

                return result;
            }

            if (!isForEveryone(resource)) {
                reading.cannotShare();
            }

            if (!reading.isShareable()) {
                warnOnce(base, reading.unpurged());

                return result;
            }

            // What is embedded is not in this state, so it only decides about the ETag
            dependOnDeclared(cache, invocation.getMethod(), resource, arguments, reading);
            readEmbeds(cache, invocation.getMethod().getAnnotationsByType(Embed.class), resource, arguments, reading);
            var versions = reading.versions();
            var complete = reading.isComplete();
            var entry = new Entry(withValidators(resource, complete), versions, complete);
            // What was found to depend on only while it was read may have been purged since: the version is then the new
            // one, and what was read before it the old state
            if (versions.size() == own || cache.purges().equals(purges)) {
                cache.keep(key, entry);
                keptNow = entry;
            }

            onlyEmbedsMayNotBeShared = true;

            return entry.resource();
        } finally {
            Reading.setCurrent(outer);
            if (outer == null) {
                if (keptNow == null) {
                    cache.forget(reading.unneeded());
                }
            } else {
                // Also of a refused request: a 404 that was embedded can become a 200
                if (keptNow == null) {
                    outer.include(reading);
                } else {
                    outer.include(keptNow);
                }

                if (!onlyEmbedsMayNotBeShared && !reading.isShareable()) {
                    var unpurged = reading.unpurged();
                    if (unpurged == null) {
                        outer.cannotShare();
                    } else {
                        outer.hasReadUnpurged(unpurged);
                    }
                }
            }
        }
    }

    private static Set<String> declared(java.lang.reflect.Method handler) {
        return Arrays.stream(handler.getAnnotationsByType(DependsOnResource.class))
                .map(depends -> LinkTemplate.parse(depends.uri()).base()).collect(Collectors.toUnmodifiableSet());
    }

    /** @param unpurged null when it is not kept for another reason, which its answer or the transaction shows */
    private void warnOnce(String base, @Nullable String unpurged) {
        if (unpurged != null && warned.add(base)) {
            LOG.warn(("%s is not kept: for its body it read %s, which is no @CacheableResource, so nobody would tell when that changes. "
                    + "Give %s a @CacheableResource, or declare it with @DependsOnResource and purge it with @Purge").formatted(base, unpurged, unpurged));
        }
    }

    private static void dependOnDeclared(
            ResourceCache cache, java.lang.reflect.Method handler, Resource<?> resource, Map<String, Object> arguments, Reading reading) {
        var values = new HashMap<>(BodyValues.of(resource.content()));
        values.putAll(arguments);
        for (var depends : handler.getAnnotationsByType(DependsOnResource.class)) {
            for (var uri : expand(LinkTemplate.parse(depends.uri()), values)) {
                cache.dependOn(cache.tagsOfState(uri.base(), uri.query()), reading);
            }
        }
    }

    /**
     * Requests the embeds before the client does, which then finds them kept: the ETag has to change when they do. With an
     * executor for the embeds, at once.
     *
     * <p>An observer is not told: the log of a request is the same with and without a cache.
     */
    private void readEmbeds(ResourceCache cache, Embed[] embeds, Resource<?> resource, Map<String, Object> arguments, Reading reading) {
        if (resource.code() >= 300) {
            return;
        }

        var values = new HashMap<>(BodyValues.of(resource.content()));
        values.putAll(arguments);
        var uris = new LinkedHashSet<AppUri>();
        for (var embed : embeds) {
            var uri = LinkTemplate.parse(embed.src()).expand(values);
            if (!cache.isFilled(uri)) {
                continue;
            }

            if (cache.keeps(uri.base())) {
                uris.add(uri);
            } else {
                reading.isIncomplete();
            }
        }

        if (!uris.isEmpty()) {
            var own = options.getObject();
            var client = new ResourceClient(registry.getObject(), own.withObserver(ResourceObserver.NONE).withEmbeds(STATE_IS_READ));
            Read.all(uris.stream().map(uri -> (Runnable) () -> readState(client, uri)).toList(), own.embeds());
        }
    }

    /** Its own embeds have been read where its state was, so the client need not go on to them. */
    private static void readState(ResourceClient client, AppUri uri) {
        try {
            client.request(Method.GET, uri.base(), uri.query());
        } catch (StateIsRead e) {
            // It is kept now
        }
    }

    private static final Executor STATE_IS_READ = embed -> {
        throw new StateIsRead();
    };

    private static final class StateIsRead extends RuntimeException {
        private static final long serialVersionUID = 1L;

        StateIsRead() {
            super(null, null, false, false);
        }
    }

    private static Resource<?> withValidators(Resource<?> resource, boolean etag) {
        var kept = resource.headers().containsKey(HttpHeaders.CACHE_CONTROL) ? resource : resource.withHeader(HttpHeaders.CACHE_CONTROL, CACHE_CONTROL);

        // Not a hash of the body: a state that comes back must not make an answer in between valid again
        return !etag ? kept : kept.withHeader(HttpHeaders.ETAG, '"' + UUID.randomUUID().toString() + '"')
                .withHeader(HttpHeaders.LAST_MODIFIED, DateTimeFormatter.RFC_1123_DATE_TIME.format(Instant.now().atOffset(ZoneOffset.UTC)));
    }

    private static boolean isForEveryone(Resource<?> resource) {
        var headers = resource.headers();
        var control = headers.getOrDefault(HttpHeaders.CACHE_CONTROL, "").toLowerCase(Locale.ROOT);

        return List.of(HttpHeaders.SET_COOKIE, HttpHeaders.VARY).stream().noneMatch(headers::containsKey)
                && !control.contains("private") && !control.contains("no-store");
    }
}
