package street.web;

import bear.resource.AppUri;
import bear.resource.LinkStep;
import bear.resource.Method;
import bear.resource.ParameterConverter;
import bear.resource.ResourceObserver;
import java.lang.reflect.Parameter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.core.MethodParameter;
import org.springframework.core.convert.TypeDescriptor;
import org.springframework.stereotype.Component;

/**
 * Lists in a request, as PHP writes them: {@code shopIds[0]=7&shopIds[1]=2}.
 *
 * <p>The framework gives a converter one value of the request, so this also observes the request, and finds the values
 * of a list there. A list parameter is declared with {@code @Default("")}, for the request that sends none.
 */
@Component
public class ListParameters implements ParameterConverter, ResourceObserver {
    private final ThreadLocal<@Nullable Map<String, String>> request = new ThreadLocal<>();
    private final ApplicationConversionService conversion = new ApplicationConversionService();

    /** The names and values that send a list. */
    public static Map<String, Object> of(String name, List<?> values) {
        var query = new LinkedHashMap<String, Object>();
        for (var value : values) {
            query.put(name + '[' + query.size() + ']', value);
        }

        return query;
    }

    @Override
    public Object convert(String value, Parameter parameter) {
        var type = new TypeDescriptor(MethodParameter.forParameter(parameter));
        if (parameter.getType() != List.class) {
            return required(conversion.convert(value, type), value);
        }

        if (!value.isEmpty()) {
            throw new IllegalArgumentException("'" + value + "' is not a list");
        }

        return required(conversion.convert(values(parameter.getName()), type), value);
    }

    private static Object required(@Nullable Object converted, String value) {
        if (converted == null) {
            throw new IllegalArgumentException("'" + value + "' is empty");
        }

        return converted;
    }

    private List<String> values(String name) {
        var query = request.get();
        if (query == null) {
            return List.of();
        }

        // Several values of one name, as name[] sends them, reach a resource as the first one only
        if (query.containsKey(name + "[]")) {
            throw new IllegalArgumentException(name + "[] needs an index");
        }

        var indexed = Pattern.compile(Pattern.quote(name) + "\\[\\d+]").asMatchPredicate();

        return query.entrySet().stream().filter(entry -> indexed.test(entry.getKey())).map(Map.Entry::getValue).toList();
    }

    @Override
    public Scope linkRequest(Method method, AppUri uri, List<LinkStep> links) {
        return ResourceObserver.NONE.linkRequest(method, uri, links);
    }

    /** The parameters are converted as soon as the request opens, before it makes any other. */
    @Override
    public Scope resourceRequest(Method method, AppUri uri) {
        var outer = request.get();
        request.set(uri.query());

        return new Scope() {
            @Override
            public void close(int code) {
                restore();
            }

            @Override
            public void fail(RuntimeException exception) {
                restore();
            }

            private void restore() {
                if (outer == null) {
                    request.remove();
                } else {
                    request.set(outer);
                }
            }
        };
    }
}
