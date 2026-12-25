package bear.resource.spring;

import bear.resource.AppUri;
import bear.resource.BodyTree;
import bear.resource.BodyValues;
import bear.resource.Link;
import bear.resource.LinkTemplate;
import bear.resource.Method;
import bear.resource.ResourceRegistry;
import bear.resource.Response;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** A response as HAL: its body, the resources embedded in it and the links that can follow it. An embed that was refused is left out. */
public final class HalRenderer {
    private final ResourceRegistry registry;
    private final BodyTree trees;

    HalRenderer(ResourceRegistry registry, BodyTree trees) {
        this.registry = registry;
        this.trees = trees;
    }

    public Map<String, @Nullable Object> render(Response response) {
        var hal = body(response.content());
        if (response.resource().isError()) {
            return hal;
        }

        var embedded = new LinkedHashMap<String, Object>();
        response.embedded().forEach((rel, resource) -> {
            if (!resource.resource().isError()) {
                embedded.put(rel, render(resource));
            }
        });
        if (!embedded.isEmpty()) {
            hal.put("_embedded", embedded);
        }

        var links = new LinkedHashMap<String, Object>();
        links.put("self", Map.of("href", self(response)));
        for (var link : registry.get(response.uri().base()).links(response.method())) {
            links.put(link.rel(), link(link, BodyValues.of(response.origin())));
        }

        hal.put("_links", links);

        return hal;
    }

    /** Without links, as a refusal is. */
    Map<String, @Nullable Object> body(@Nullable Object content) {
        var hal = new LinkedHashMap<String, @Nullable Object>();
        switch (trees.of(content)) {
            case Map<?, ?> map -> map.forEach((name, value) -> hal.put(String.valueOf(name), value));
            case null -> { }
            case Object value -> hal.put("value", value);
        }

        return hal;
    }

    /** Without what was sent to be written, nor what the resource does not take: a URI is kept in logs. */
    private String self(Response response) {
        if (response.method() != Method.GET) {
            return response.uri().path();
        }

        var parameters = registry.get(response.uri().base()).parameters(Method.GET);
        var query = new LinkedHashMap<>(response.uri().query());
        query.keySet().retainAll(parameters);

        return AppUri.parse(response.uri().base()).withQuery(query).pathAndQuery();
    }

    private static Map<String, Object> link(Link link, Map<String, Object> values) {
        var template = LinkTemplate.parse(link.href());
        var missing = template.missing(values).stream().map(name -> template.lists().contains(name) ? name + "*" : name).toList();
        var href = template.expand(values).pathAndQuery();
        var attributes = new LinkedHashMap<String, Object>();
        if (missing.isEmpty()) {
            attributes.put("href", href);
        } else {
            attributes.put("href", href + (href.contains("?") ? "{&" : "{?") + String.join(",", missing) + "}");
            attributes.put("templated", true);
        }

        if (link.method() != Method.GET) {
            attributes.put("method", link.method().name().toLowerCase(Locale.ROOT));
        }

        return attributes;
    }
}
