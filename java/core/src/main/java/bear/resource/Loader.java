package bear.resource;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

/** A {@link DataLoader} with the types it was written for. */
record Loader(Class<?> type, Supplier<? extends DataLoader<?, ?>> instance) {
    /** What keeps the loader from taking the parameters of a link, or nothing. */
    static String reasonBroken(Class<?> type, LinkTemplate template) {
        if (!(argument(type, 0) instanceof Class<?> key) || !key.isRecord()) {
            return type.getSimpleName() + " does not say which record its key is";
        }

        var parameters = new TreeSet<>(template.names());
        var components = new TreeSet<>(Arguments.names(Arguments.constructor(key)));

        return parameters.equals(components) ? ""
                : "the key of %s has %s, and the link has %s".formatted(type.getSimpleName(), components, parameters);
    }

    /** The body for each URI. */
    @SuppressWarnings("unchecked")
    Map<AppUri, @Nullable Object> load(List<AppUri> uris, ParameterConverter converter) {
        var keyType = (Class<?>) argument(type, 0);
        var keys = new LinkedHashMap<AppUri, Record>();
        for (var uri : uris) {
            keys.put(uri, (Record) Arguments.input(keyType, uri.query(), Map.of(), converter));
        }

        var asked = Set.copyOf(keys.values());
        var loaded = ((DataLoader<Record, ?>) instance.get()).load(asked);
        for (var key : loaded.keySet()) {
            if (!asked.contains(key)) {
                throw new LinkException(type.getName() + " answered for " + key + ", which was not asked for");
            }
        }

        var none = isList(argument(type, 1)) ? List.of() : null;
        var bodies = new LinkedHashMap<AppUri, @Nullable Object>();
        keys.forEach((uri, key) -> {
            var body = loaded.get(key);
            bodies.put(uri, body == null ? none : body);
        });

        return bodies;
    }

    private static boolean isList(@Nullable Type body) {
        return (body instanceof ParameterizedType generic ? generic.getRawType() : body) == List.class;
    }

    /** What the class, or one it extends, writes between the brackets of {@code DataLoader<K, V>}. */
    private static @Nullable Type argument(@Nullable Class<?> type, int index) {
        if (type == null) {
            return null;
        }

        for (var parent : type.getGenericInterfaces()) {
            if (parent instanceof ParameterizedType generic && generic.getRawType() == DataLoader.class) {
                return generic.getActualTypeArguments()[index];
            }
        }

        for (var parent : type.getInterfaces()) {
            var found = argument(parent, index);
            if (found != null) {
                return found;
            }
        }

        return argument(type.getSuperclass(), index);
    }
}
