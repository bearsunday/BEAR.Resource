package bear.resource;

import java.lang.reflect.Constructor;
import java.lang.reflect.Executable;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/** Fills the parameters of a resource method from a request. A record takes a parameter for each component. */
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

    /** The names of the parameters that take a list. */
    static Set<String> lists(Executable handler) {
        var names = new HashSet<String>();
        for (var parameter : handler.getParameters()) {
            if (parameter.getType().isRecord() && parameter.getType() != UploadedFile.class) {
                names.addAll(lists(constructor(parameter.getType())));
            } else if (parameter.getType() == List.class) {
                names.add(parameter.getName());
            }
        }

        return names;
    }

    /** What no request could fill, or nothing. */
    static String reasonBroken(Executable handler) {
        return reasonBroken(handler, new HashSet<>());
    }

    /** @param rows the rows that have been looked at: a row may have a list of its own kind */
    private static String reasonBroken(Executable handler, Set<Class<?>> rows) {
        for (var parameter : handler.getParameters()) {
            var type = parameter.getType();
            var name = parameter.getName();
            var defaultValue = parameter.getAnnotation(Default.class);
            if (type.isRecord() && type != UploadedFile.class) {
                var reason = reasonBroken(constructor(type), rows);
                if (!reason.isEmpty()) {
                    return reason;
                }
            } else if (type == List.class) {
                var element = elementTypeOrNull(parameter);
                if (element == null || element == UploadedFile.class) {
                    return "the list " + name + " needs a class of values, such as List<String>";
                }

                if (element.isRecord() && rows.add(element)) {
                    var reason = reasonRowBroken(name, element, rows);
                    if (!reason.isEmpty()) {
                        return reason;
                    }
                }
            } else if (type.isArray() || Collection.class.isAssignableFrom(type)) {
                return name + " is a " + type.getSimpleName() + "; several values are a List";
            } else if (type.isPrimitive() && defaultValue == null && parameter.getAnnotatedType().isAnnotationPresent(Nullable.class)) {
                return "@Nullable %s %s cannot be null; take a class such as Integer, or give it a @Default".formatted(type.getSimpleName(), name);
            } else if (defaultValue != null && defaultValue.value().length != 1) {
                return name + " takes one value, and its @Default has " + defaultValue.value().length;
            }
        }

        return "";
    }

    /** The columns of a row have a name each, with nothing between it and the row. */
    private static String reasonRowBroken(String list, Class<?> row, Set<Class<?>> rows) {
        for (var column : constructor(row).getParameters()) {
            if (column.getType().isRecord()) {
                return "a row of %s has the %s %s; a row takes texts and lists".formatted(list, column.getType().getSimpleName(), column.getName());
            }
        }

        return reasonBroken(constructor(row), rows);
    }

    /** What the request gives the parameters, by name: nothing else that it sent. */
    static Map<String, Object> given(Executable handler, Map<String, Object> query) {
        var given = new HashMap<String, Object>();
        for (var parameter : handler.getParameters()) {
            if (parameter.getType().isRecord() && parameter.getType() != UploadedFile.class) {
                given.putAll(given(constructor(parameter.getType()), query));
            } else {
                var value = given(parameter, query);
                if (value != null) {
                    given.put(parameter.getName(), value);
                }
            }
        }

        return given;
    }

    /** A text or a list. A form sends a field its user left empty too, which is nothing unless a text is asked for. */
    private static @Nullable Object given(Parameter parameter, Map<String, Object> query) {
        var value = query.get(parameter.getName());
        var type = parameter.getType() == List.class ? elementTypeOrNull(parameter) : parameter.getType();
        if (value == null || type == String.class || !Fields.list(value).contains("")) {
            return value;
        }

        var texts = Fields.list(value).stream().filter(text -> !text.equals("")).toList();

        return texts.isEmpty() ? null : texts;
    }

    /** The values of the parameters that have a {@link Default}. */
    static Map<String, Object> defaults(Executable handler) {
        var defaults = new HashMap<String, Object>();
        for (var parameter : handler.getParameters()) {
            var value = parameter.getAnnotation(Default.class);
            if (parameter.getType().isRecord() && parameter.getType() != UploadedFile.class) {
                defaults.putAll(defaults(constructor(parameter.getType())));
            } else if (value != null) {
                defaults.put(parameter.getName(), value(parameter, value));
            }
        }

        return defaults;
    }

    /** @throws ResourceException with everything that does not fit, not only the first */
    static @Nullable Object[] of(Method handler, Map<String, Object> query, Map<String, UploadedFile> files, ParameterConverter converter) {
        var refused = new Refused();
        var arguments = of(handler, query, files, converter, refused);
        refused.raise(handler.getDeclaringClass());

        return arguments;
    }

    /** One record, as {@link #of} fills it. */
    static Object input(Class<?> type, Map<String, Object> query, Map<String, UploadedFile> files, ParameterConverter converter) {
        var refused = new Refused();
        var input = input(type, query, files, converter, refused);
        refused.raise(type);

        return Objects.requireNonNull(input);
    }

    /** What did not fit, and the exception behind the first that has one. */
    private static final class Refused {
        private final List<InputError> errors = new ArrayList<>();
        private @Nullable Throwable cause;

        /** The row the parameters are of, as {@code guests.0}, or nothing. */
        private String row = "";

        /** Null, to go on with the next parameter. */
        private @Nullable Object add(String field, String type, String message, @Nullable Throwable cause) {
            errors.add(new InputError(place(field), type, message));
            this.cause = this.cause == null ? cause : this.cause;

            return null;
        }

        private String place(String field) {
            return row.isEmpty() || field.isEmpty() ? row + field : row + '.' + field;
        }

        private @Nullable Object in(String item, Supplier<@Nullable Object> read) {
            var outer = row;
            row = place(item);
            try {
                return read.get();
            } finally {
                row = outer;
            }
        }

        private void raise(Class<?> resource) {
            if (!errors.isEmpty()) {
                var message = errors.stream().map(InputError::message).collect(Collectors.joining(", "));

                throw ResourceException.input(resource, message, errors, cause);
            }
        }
    }

    private static @Nullable Object[] of(
            Executable handler, Map<String, Object> query, Map<String, UploadedFile> files, ParameterConverter converter, Refused refused) {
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
            Class<?> type, Map<String, Object> query, Map<String, UploadedFile> files, ParameterConverter converter, Refused refused) {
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

    private static @Nullable Object value(Parameter parameter, Map<String, Object> query, ParameterConverter converter, Refused refused) {
        var name = parameter.getName();
        var mistaken = parameter.getType() == List.class ? Fields.mistakenFor(name, query.keySet()) : null;
        if (mistaken != null) {
            // Left out, as a name nobody knows is, it would be gone without a word
            return refused.add(name, "invalid", "The field %s is not read; the names of the list are as %s[0]%s".formatted(
                    refused.place(mistaken), name, elementType(parameter).isRecord() ? column(elementType(parameter)) : ""), null);
        }

        var value = given(parameter, query);
        if (value == null) {
            var defaultValue = parameter.getAnnotation(Default.class);
            if (defaultValue == null) {
                if (parameter.getAnnotatedType().isAnnotationPresent(Nullable.class)) {
                    return null;
                }

                return refused.add(name, "required", "The parameter " + refused.place(name) + " is required", null);
            }

            value = value(parameter, defaultValue);
        }

        if (parameter.getType() == List.class) {
            var type = elementType(parameter);
            var items = Fields.list(value);
            var elements = new ArrayList<@Nullable Object>();
            for (var i = 0; i < items.size(); i++) {
                elements.add(element(name + '.' + i, items.get(i), type, parameter, converter, refused));
            }

            return Collections.unmodifiableList(elements);
        }

        return value instanceof String text
                ? convert(name, text, parameter.getType(), parameter, converter, refused)
                : refused.add(name, "type", "The parameter " + refused.place(name) + " takes one value, not a list", null);
    }

    /** The first of a row, for an example of its names. */
    private static String column(Class<?> row) {
        var components = row.getRecordComponents();

        return components.length == 0 ? "" : '[' + components[0].getName() + ']';
    }

    @SuppressWarnings("unchecked")
    private static @Nullable Object element(
            String place, Object item, Class<?> type, Parameter parameter, ParameterConverter converter, Refused refused) {
        if (item instanceof String text) {
            return convert(place, text, type, parameter, converter, refused);
        }

        return type.isRecord()
                ? refused.in(place, () -> input(type, (Map<String, Object>) item, Map.of(), converter, refused))
                : refused.add(place, "type", "The parameter " + refused.place(place) + " is not a " + type.getSimpleName(), null);
    }

    private static @Nullable Object convert(
            String field, String value, Class<?> type, Parameter parameter, ParameterConverter converter, Refused refused) {
        try {
            return converter.convert(value, type, parameter);
        } catch (RuntimeException e) {
            return refused.add(field, "type", "The parameter " + refused.place(field) + " is not a " + type.getSimpleName(), e);
        }
    }

    /** As a request would give it: a text, or a list of them. */
    private static Object value(Parameter parameter, Default value) {
        return parameter.getType() == List.class ? List.of(value.value()) : value.value()[0];
    }

    /** What a list holds; null for a type that is not a class, as in {@code List<?>}. */
    private static @Nullable Class<?> elementTypeOrNull(Parameter parameter) {
        var element = parameter.getParameterizedType() instanceof ParameterizedType list ? list.getActualTypeArguments()[0] : null;

        return (element instanceof ParameterizedType generic ? generic.getRawType() : element) instanceof Class<?> type ? type : null;
    }

    private static Class<?> elementType(Parameter parameter) {
        return Objects.requireNonNull(elementTypeOrNull(parameter));
    }
}
