package bear.resource.spring;

import bear.resource.AppUri;
import bear.resource.BodyValues;
import bear.resource.Link;
import bear.resource.LinkTemplate;
import bear.resource.Method;
import bear.resource.ResourceClient;
import bear.resource.ResourceException;
import bear.resource.ResourceRegistry;
import bear.resource.Response;
import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import tools.jackson.databind.json.JsonMapper;

/** Answers the path of each resource over HTTP: the body with the links that can follow it, as HAL. */
final class HalEndpoint {
    private static final MediaType HAL = MediaType.parseMediaType("application/hal+json");

    private final ResourceRegistry registry;
    private final ResourceClient client;
    private final JsonMapper json;

    HalEndpoint(ResourceRegistry registry, ResourceClient client, JsonMapper json, RequestMappingHandlerMapping mapping) {
        this.registry = registry;
        this.client = client;
        this.json = json;
        for (var entry : registry.entries()) {
            for (var method : entry.handlers().keySet()) {
                var path = AppUri.parse(entry.uri()).path();
                var info = RequestMappingInfo.paths(path).methods(RequestMethod.valueOf(method.name()))
                        .options(mapping.getBuilderConfiguration()).build();
                try {
                    var handler = Handler.class.getDeclaredMethod("handle", HttpServletRequest.class);
                    mapping.registerMapping(info, new Handler(this, method, entry.uri()), handler);
                } catch (NoSuchMethodException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
    }

    record Handler(HalEndpoint endpoint, Method method, String uri) {
        ResponseEntity<Object> handle(HttpServletRequest request) {
            var query = new LinkedHashMap<String, String>();
            request.getParameterMap().forEach((name, values) -> query.put(name, values[0]));

            return endpoint.answer(method, AppUri.parse(uri).withQuery(query));
        }
    }

    private ResponseEntity<Object> answer(Method method, AppUri uri) {
        try {
            var response = client.request(method, uri.toString());
            var answer = ResponseEntity.status(response.code()).contentType(HAL);
            response.resource().headers().forEach(answer::header);
            var content = response.content();

            return content == null ? answer.build() : answer.body(hal(response, content));
        } catch (ResourceException e) {
            if (e.code() >= 500) {
                throw e;
            }

            return ResponseEntity.status(e.code()).contentType(HAL).body(Map.of("message", String.valueOf(e.getMessage())));
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> hal(Response response, Object content) {
        var hal = new LinkedHashMap<String, Object>(json.convertValue(content, Map.class));
        if (response.resource().isError()) {
            return hal;
        }

        var links = new LinkedHashMap<String, Object>();
        links.put("self", Map.of("href", response.uri().toString().substring(response.uri().base().indexOf(response.uri().path()))));
        for (var link : registry.get(response.uri().base()).links(response.method())) {
            links.put(link.rel(), halLink(link, BodyValues.of(content)));
        }

        hal.put("_links", links);

        return hal;
    }

    private static Map<String, Object> halLink(Link link, Map<String, Object> values) {
        var template = LinkTemplate.parse(link.href());
        var path = AppUri.parse(template.base()).path();
        var missing = template.missing(values);
        var attributes = new LinkedHashMap<String, Object>();
        if (missing.isEmpty()) {
            var uri = template.expand(values);
            attributes.put("href", uri.toString().replace(uri.base(), path));
        } else {
            attributes.put("href", path + "{?" + String.join(",", template.names()) + "}");
            attributes.put("templated", true);
        }

        if (link.method() != Method.GET) {
            attributes.put("method", link.method().name().toLowerCase(java.util.Locale.ROOT));
        }

        return attributes;
    }
}
