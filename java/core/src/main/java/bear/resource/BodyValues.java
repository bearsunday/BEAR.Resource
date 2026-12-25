package bear.resource;

import java.lang.reflect.InvocationTargetException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Reads the values a link href takes from a body: the components of a record, or the entries of a map. */
public final class BodyValues {
    private BodyValues() {
    }

    public static Map<String, Object> of(@Nullable Object body) {
        var values = new LinkedHashMap<String, Object>();
        if (body instanceof Map<?, ?> map) {
            map.forEach((key, value) -> {
                if (value != null) {
                    values.put(String.valueOf(key), value);
                }
            });
        } else if (body instanceof Record) {
            for (var component : body.getClass().getRecordComponents()) {
                var accessor = component.getAccessor();
                try {
                    accessor.setAccessible(true);
                    var value = accessor.invoke(body);
                    if (value != null) {
                        values.put(component.getName(), value);
                    }
                } catch (IllegalAccessException | InvocationTargetException e) {
                    throw new IllegalStateException("Cannot read " + component + " of " + body.getClass(), e);
                }
            }
        }

        return Collections.unmodifiableMap(values);
    }
}
