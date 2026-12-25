package bear.resource;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Parameter;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Requests resources by URI and follows the links they declare. */
public final class ResourceClient {
    /** Which links a client follows. */
    public enum LinkPolicy {
        /** GET links only. A URI alone never changes anything, so this is the policy of an application. */
        SAFE,
        /** Every link with the method it declares, and the Location of a 303, as a user of the application does. */
        DECLARED
    }

    private final ResourceRegistry registry;
    private final ParameterConverter converter;
    private final ResourceObserver observer;
    private final LinkPolicy policy;

    public ResourceClient(ResourceRegistry registry, ParameterConverter converter, ResourceObserver observer, LinkPolicy policy) {
        this.registry = registry;
        this.converter = converter;
        this.observer = observer;
        this.policy = policy;
    }

    public Response get(String uri) {
        return request(Method.GET, uri);
    }

    public Response request(Method method, String uri) {
        var request = AppUri.parse(uri);
        if (request.links().isEmpty()) {
            return invoke(method, request);
        }

        var scope = observer.linkRequest(method, request, request.links());
        try {
            var response = follow(method, request);
            scope.close(response.code());

            return response;
        } catch (RuntimeException e) {
            scope.fail(e);

            throw e;
        }
    }

    private Response follow(Method method, AppUri request) {
        var current = locate(invoke(method, request));
        for (var step : request.links()) {
            if (current.resource().isError()) {
                return current;
            }

            current = locate(follow(step, current));
        }

        return current;
    }

    private Response follow(LinkStep step, Response current) {
        var links = registry.get(current.uri().base()).links(current.method());
        for (var link : links) {
            if (!link.rel().equals(step.rel())) {
                continue;
            }

            if (policy == LinkPolicy.SAFE && link.method() != Method.GET) {
                throw new LinkException("rel:%s is a %s link; this client follows only GET links".formatted(link.rel(), link.method()));
            }

            var uri = LinkTemplate.parse(link.href()).expand(BodyValues.of(current.content())).withQuery(step.query());

            return invoke(link.method(), uri);
        }

        throw new LinkException("%s %s has no link rel:%s. It has %s".formatted(
                current.method(), current.uri(), step.rel(), links.stream().map(Link::rel).toList()));
    }

    /** The response itself, or the resource the Location of a 303 names. */
    private Response locate(Response response) {
        if (policy == LinkPolicy.SAFE || response.code() != 303) {
            return response;
        }

        var location = response.resource().headers().get(Resource.LOCATION);
        if (location == null) {
            throw new LinkException(response.uri() + " answered 303 without a Location");
        }

        var located = invoke(Method.GET, response.uri().locate(location));
        if (located.code() == 303) {
            throw new LinkException(located.uri() + ", the Location of " + response.uri() + ", redirects again");
        }

        return located;
    }

    private Response invoke(Method method, AppUri uri) {
        var scope = observer.resourceRequest(method, uri);
        try {
            var entry = registry.get(uri.base());
            var response = new Response(method, uri, call(entry, entry.handler(method), uri.query()));
            scope.close(response.code());

            return response;
        } catch (RuntimeException e) {
            scope.fail(e);

            throw e;
        }
    }

    private Resource<?> call(ResourceRegistry.Entry entry, java.lang.reflect.Method handler, Map<String, String> query) {
        var parameters = handler.getParameters();
        var arguments = new Object[parameters.length];
        for (var i = 0; i < parameters.length; i++) {
            arguments[i] = argument(parameters[i], query);
        }

        try {
            return (Resource<?>) handler.invoke(entry.instance().get(), arguments);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException cause) {
                throw cause;
            }

            if (e.getCause() instanceof Error error) {
                throw error;
            }

            throw new ResourceException(500, handler + " failed", e.getCause());
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private @Nullable Object argument(Parameter parameter, Map<String, String> query) {
        var value = query.get(parameter.getName());
        if (value == null) {
            var defaultValue = parameter.getAnnotation(Default.class);
            if (defaultValue == null) {
                if (parameter.getAnnotatedType().isAnnotationPresent(Nullable.class)) {
                    return null;
                }

                throw new ResourceException(400, "The parameter " + parameter.getName() + " is required");
            }

            value = defaultValue.value();
        }

        try {
            return converter.convert(value, parameter);
        } catch (RuntimeException e) {
            throw new ResourceException(400, "The parameter " + parameter.getName() + " is not a " + parameter.getType().getSimpleName(), e);
        }
    }
}
