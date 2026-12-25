package lending.domain;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.Nullable;

/** Whether equipment can be reserved for a period. It is never stored: it needs the period, and the day. */
public enum Availability {
    @JsonProperty("free") FREE,
    @JsonProperty("taken") TAKEN,
    @JsonProperty("broken") BROKEN;

    public static Availability of(@Nullable String trouble, boolean taken) {
        return trouble != null ? BROKEN : taken ? TAKEN : FREE;
    }
}
