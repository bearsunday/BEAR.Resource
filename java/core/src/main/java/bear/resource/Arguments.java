package bear.resource;

import java.lang.reflect.Constructor;
import java.lang.reflect.Executable;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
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

    /** The parameters a request fills, one for each of {@link #names}. */
    static List<Parameter> inputs(Executable handler) {
        var inputs = new ArrayList<Parameter>();
        for (var parameter : handler.getParameters()) {
            if (parameter.getType().isRecord() && parameter.getType() != UploadedFile.class) {
                inputs.addAll(inputs(constructor(parameter.getType())));
            } else {
                inputs.add(parameter);
            }
        }

        return inputs;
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

    /** @throws ResourceException with everything that does not fit, not only the first */
    static @Nullable Object[] of(Method handler, Map<String, String> query, Map<String, UploadedFile> files, ParameterConverter converter) {
        var refused = new Refused();
        var arguments = of(handler, query, files, converter, refused);
        refused.raise(handler.getDeclaringClass());

        return arguments;
    }

    /** One record, as {@link #of} fills it. */
    static Object input(Class<?> type, Map<String, String> query, Map<String, UploadedFile> files, ParameterConverter converter) {
        var refused = new Refused();
        var input = input(type, query, files, converter, refused);
        refused.raise(type);

        return Objects.requireNonNull(input);
    }

    /** What did not fit, and the exception behind the first that has one. */
    private static final class Refused {
        private final List<InputError> errors = new ArrayList<>();
        private @Nullable Throwable cause;

        /** Null, to go on with the next parameter. */
        private @Nullable Object add(String field, String type, String message, @Nullable Throwable cause) {
            errors.add(new InputError(field, type, message));
            this.cause = this.cause == null ? cause : this.cause;

            return null;
        }

        private void raise(Class<?> resource) {
            if (!errors.isEmpty()) {
                var message = errors.stream().map(InputError::message).collect(Collectors.joining(", "));

                throw ResourceException.input(resource, message, errors, cause);
            }
        }
    }

    private static @Nullable Object[] of(
            Executable handler, Map<String, String> query, Map<String, UploadedFile> files, ParameterConverter converter, Refused refused) {
        var parameters = handler.getParameters();
        var arguments = new @Nullable Object[parameters.length];
        for (var i = 0; i < parameters.length; i++) {
            var type = parameters[i].getType();
            if (type == UploadedFile.class) {
                arguments[i] = file(parameters[i], files, refused);
            } else if (type.isRecord()) {
                arguments[i] = input(type, query, files, converter, refused);
            } else {
                arguments[i] = value(parameters[i], query, converter, refused);
            }
        }

        return arguments;
    }

    private static @Nullable Object input(
            Class<?> type, Map<String, String> query, Map<String, UploadedFile> files, ParameterConverter converter, Refused refused) {
        var constructor = constructor(type);
        var before = refused.errors.size();
        var components = of(constructor, query, files, converter, refused);
        if (refused.errors.size() > before) {
            return null;
        }

        try {
            return constructor.newInstance(components);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof ResourceException own) {
                throw own;
            }

            // Only what the record says of its input is for the one who sent it
            if (e.getCause() instanceof IllegalArgumentException) {
                return refused.add("", "invalid", String.valueOf(e.getCause().getMessage()), e.getCause());
            }

            throw new ResourceException(500, constructor + " failed", e.getCause());
        } catch (InstantiationException | IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static @Nullable Object file(Parameter parameter, Map<String, UploadedFile> files, Refused refused) {
        var file = files.get(parameter.getName());
        if (file == null && !parameter.getAnnotatedType().isAnnotationPresent(Nullable.class)) {
            return refused.add(parameter.getName(), "required", "The file " + parameter.getName() + " is required", null);
        }

        return file;
    }

    static Constructor<?> constructor(Class<?> type) {
        try {
            var constructor = type.getDeclaredConstructor(
                    Arrays.stream(type.getRecordComponents()).map(RecordComponent::getType).toArray(Class<?>[]::new));
            constructor.setAccessible(true);

            return constructor;
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }

    private static @Nullable Object value(Parameter parameter, Map<String, String> query, ParameterConverter converter, Refused refused) {
        var value = query.get(parameter.getName());
        if (value == null) {
            var defaultValue = parameter.getAnnotation(Default.class);
            if (defaultValue == null) {
                if (parameter.getAnnotatedType().isAnnotationPresent(Nullable.class)) {
                    return null;
                }

                return refused.add(parameter.getName(), "required", "The parameter " + parameter.getName() + " is required", null);
            }

            value = defaultValue.value();
        }

        try {
            return converter.convert(value, parameter);
        } catch (RuntimeException e) {
            return refused.add(
                    parameter.getName(), "type", "The parameter " + parameter.getName() + " is not a " + parameter.getType().getSimpleName(), e);
        }
    }
}
