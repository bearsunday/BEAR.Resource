package bear.resource;

import java.lang.reflect.Constructor;
import java.lang.reflect.Executable;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Parameter;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Fills the parameters of a resource method from a request. A record takes one value for each component. */
final class Arguments {
    private Arguments() {
    }

    /** The names a request gives the parameters by. */
    static List<String> names(Executable handler) {
        var names = new ArrayList<String>();
        for (var parameter : handler.getParameters()) {
            if (parameter.getType().isRecord() && parameter.getType() != UploadedFile.class) {
                names.addAll(names(constructor(parameter.getType())));
            } else {
                names.add(parameter.getName());
            }
        }

        return names;
    }

    /** The names a request has to give. */
    static List<String> required(Executable handler) {
        var names = new ArrayList<String>();
        for (var parameter : handler.getParameters()) {
            if (parameter.getType().isRecord() && parameter.getType() != UploadedFile.class) {
                names.addAll(required(constructor(parameter.getType())));
            } else if (!parameter.isAnnotationPresent(Default.class) && !parameter.getAnnotatedType().isAnnotationPresent(Nullable.class)) {
                names.add(parameter.getName());
            }
        }

        return names;
    }

    /** The values of the parameters that have a {@link Default}. */
    static Map<String, String> defaults(Executable handler) {
        var defaults = new HashMap<String, String>();
        for (var parameter : handler.getParameters()) {
            var value = parameter.getAnnotation(Default.class);
            if (parameter.getType().isRecord() && parameter.getType() != UploadedFile.class) {
                defaults.putAll(defaults(constructor(parameter.getType())));
            } else if (value != null) {
                defaults.put(parameter.getName(), value.value());
            }
        }

        return defaults;
    }

    static @Nullable Object[] of(Executable handler, Map<String, String> query, Map<String, UploadedFile> files, ParameterConverter converter) {
        var parameters = handler.getParameters();
        var arguments = new @Nullable Object[parameters.length];
        for (var i = 0; i < parameters.length; i++) {
            var type = parameters[i].getType();
            if (type == UploadedFile.class) {
                arguments[i] = file(parameters[i], files);
            } else if (type.isRecord()) {
                arguments[i] = input(type, query, files, converter);
            } else {
                arguments[i] = value(parameters[i], query, converter);
            }
        }

        return arguments;
    }

    private static Object input(Class<?> type, Map<String, String> query, Map<String, UploadedFile> files, ParameterConverter converter) {
        var constructor = constructor(type);
        try {
            return constructor.newInstance(of(constructor, query, files, converter));
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof ResourceException refused) {
                throw refused;
            }

            // Only what the record says of its input is for the one who sent it
            throw e.getCause() instanceof IllegalArgumentException
                    ? new ResourceException(400, String.valueOf(e.getCause().getMessage()), e.getCause())
                    : new ResourceException(500, constructor + " failed", e.getCause());
        } catch (InstantiationException | IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static @Nullable UploadedFile file(Parameter parameter, Map<String, UploadedFile> files) {
        var file = files.get(parameter.getName());
        if (file == null && !parameter.getAnnotatedType().isAnnotationPresent(Nullable.class)) {
            throw new ResourceException(400, "The file " + parameter.getName() + " is required");
        }

        return file;
    }

    private static Constructor<?> constructor(Class<?> type) {
        try {
            var constructor = type.getDeclaredConstructor(
                    Arrays.stream(type.getRecordComponents()).map(RecordComponent::getType).toArray(Class<?>[]::new));
            constructor.setAccessible(true);

            return constructor;
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }

    private static @Nullable Object value(Parameter parameter, Map<String, String> query, ParameterConverter converter) {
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
