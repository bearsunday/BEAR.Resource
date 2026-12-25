package approval.resource.app;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.Nullable;
import org.springframework.util.NumberUtils;

/**
 * An amount as a form sends it. Null was not sent and keeps the value. What is no number, an empty field too, stays a text,
 * for the schema to refuse: left as it was without a word, it would look saved.
 */
record NewAmount(@JsonIgnore @Nullable String amount) {
    /** What the schema sees. */
    @JsonProperty("amount")
    @Nullable Object given() {
        try {
            return number();
        } catch (IllegalArgumentException e) {
            return amount;
        }
    }

    @Nullable Integer number() {
        return amount == null ? null : NumberUtils.parseNumber(amount, Integer.class);
    }
}
