package bear.mediaquery;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** The parameters of a method by the names SQL has for them. A record is one name for each component. */
final class Binding {
    private Binding() {
    }

    static List<String> names(Method method) {
        var names = new ArrayList<String>();
        for (var parameter : method.getParameters()) {
            if (parameter.getType().isRecord()) {
                for (var component : parameter.getType().getRecordComponents()) {
                    names.add(component.getName());
                }
            } else {
                names.add(parameter.getName());
            }
        }

        return names;
    }

    static Map<String, @Nullable Object> values(Method method, @Nullable Object[] arguments) {
        var values = new LinkedHashMap<String, @Nullable Object>();
        var parameters = method.getParameters();
        for (var i = 0; i < parameters.length; i++) {
            if (!parameters[i].getType().isRecord()) {
                values.put(parameters[i].getName(), Values.toDb(arguments[i], parameters[i].getType()));

                continue;
            }

            for (var component : parameters[i].getType().getRecordComponents()) {
                try {
                    component.getAccessor().setAccessible(true);
                    values.put(component.getName(), Values.toDb(component.getAccessor().invoke(arguments[i]), component.getType()));
                } catch (IllegalAccessException | InvocationTargetException e) {
                    throw new IllegalStateException("Cannot read " + component, e);
                }
            }
        }

        return values;
    }
}
