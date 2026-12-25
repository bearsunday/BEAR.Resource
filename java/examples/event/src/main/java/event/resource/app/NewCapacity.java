package event.resource.app;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.Nullable;
import org.springframework.util.NumberUtils;

/**
 * A capacity as a form sends it. Null was not sent and keeps the value. What is no number, an empty field too, stays a text,
 * for the schema to refuse: left as it was without a word, it would look saved.
 */
record NewCapacity(@JsonIgnore @Nullable String capacity) {
    /** What the schema sees. */
    @JsonProperty("capacity")
    @Nullable Object given() {
        try {
            return number();
        } catch (IllegalArgumentException e) {
            return capacity;
        }
    }

    @Nullable Integer number() {
        return capacity == null ? null : NumberUtils.parseNumber(capacity, Integer.class);
    }
}
