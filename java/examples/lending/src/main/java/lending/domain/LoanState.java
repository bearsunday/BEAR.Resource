package lending.domain;

import com.fasterxml.jackson.annotation.JsonProperty;

/** What a loan is on a day. {@code READY}, {@code LAPSED} and {@code OVERDUE} come without anybody doing anything. */
public enum LoanState {
    @JsonProperty("reserved") RESERVED,
    @JsonProperty("ready") READY,
    @JsonProperty("lapsed") LAPSED,
    @JsonProperty("lent") LENT,
    @JsonProperty("overdue") OVERDUE,
    @JsonProperty("returned") RETURNED,
    @JsonProperty("cancelled") CANCELLED
}
