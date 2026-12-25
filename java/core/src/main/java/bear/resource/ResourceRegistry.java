package bear.resource;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;

/** The resources of an application, by URI. */
public final class ResourceRegistry {
    private final Map<String, Entry> entries = new TreeMap<>();

    /**
     * A resource and the Java methods that answer it.
     *
     * @param instance the object to call, which may be a proxy of the class the methods are read from
     */
    public record Entry(String uri, Supplier<?> instance, Map<Method, java.lang.reflect.Method> handlers) {
        public java.lang.reflect.Method handler(Method method) {
            var handler = handlers.get(method);
            if (handler == null) {
                throw new ResourceException(405, uri + " does not take " + method);
            }

            return handler;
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

        var handlers = new EnumMap<Method, java.lang.reflect.Method>(Method.class);
        for (var method : Method.values()) {
            for (var candidate : type.getDeclaredMethods()) {
                if (!candidate.getName().equals(method.handlerName()) || candidate.isBridge() || candidate.isSynthetic()) {
                    continue;
                }

                if (candidate.getReturnType() != Resource.class || handlers.containsKey(method)) {
                    throw new IllegalArgumentException(type.getName() + " needs one " + candidate.getName() + "() that returns Resource");
                }

                candidate.setAccessible(true);
                handlers.put(method, candidate);
            }
        }

        var uri = AppUri.parse(name.value()).base();
        if (entries.putIfAbsent(uri, new Entry(uri, instance, handlers)) != null) {
            throw new IllegalArgumentException("Two classes are the resource " + uri);
        }
    }

    public Entry get(String base) {
        var entry = entries.get(base);
        if (entry == null) {
            throw new ResourceException(404, "No resource " + base);
        }

        return entry;
    }

    public Collection<Entry> entries() {
        return List.copyOf(entries.values());
    }

    /**
     * Checks that every link and embed names a resource, a method it takes and parameters that method has.
     *
     * <p>A URI is text to the compiler; this finds the broken ones before the first request.
     */
    public void verifyLinks() {
        var broken = new ArrayList<String>();
        for (var entry : entries.values()) {
            for (var method : entry.handlers().keySet()) {
                for (var link : entry.links(method)) {
                    var reason = reasonBroken(link.method(), link.href());
                    if (!link.crawl().isEmpty() && link.method() != Method.GET) {
                        reason = "a crawl follows only GET links";
                    }

                    if (!reason.isEmpty()) {
                        broken.add("%s %s rel:%s -> %s %s: %s".formatted(method, entry.uri(), link.rel(), link.method(), link.href(), reason));
                    }
                }

                for (var embed : entry.embeds(method)) {
                    var reason = reasonBroken(Method.GET, embed.src());
                    if (!reason.isEmpty()) {
                        broken.add("%s %s embed:%s -> %s: %s".formatted(method, entry.uri(), embed.rel(), embed.src(), reason));
                    }
                }
            }
        }

        if (!broken.isEmpty()) {
            throw new LinkException("Broken links:\n  " + String.join("\n  ", broken));
        }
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

        return unknown.isEmpty() ? "" : "it has no parameter " + unknown;
    }
}
