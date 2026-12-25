package bear.resource;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Turns a body into the maps and lists that linked resources can be added to. */
@FunctionalInterface
public interface BodyTree {
    /** Knows records, maps and lists of them. The Spring Boot starter has one that gives what the JSON of the body has. */
    BodyTree RECORDS = new BodyTree() {
        @Override
        public @Nullable Object of(@Nullable Object body) {
            return switch (body) {
                case List<?> list -> list.stream().map(this::of).toList();
                case Record row -> new LinkedHashMap<>(BodyValues.of(row));
                case Map<?, ?> map -> new LinkedHashMap<>(map);
                case null, default -> body;
            };
        }
    };

    @Nullable Object of(@Nullable Object body);
}
