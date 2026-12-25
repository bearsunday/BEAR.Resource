package orders.domain;

import com.fasterxml.jackson.annotation.JsonProperty;

public enum OrderStatus {
    @JsonProperty("placed") PLACED,
    @JsonProperty("reserved") RESERVED,
    @JsonProperty("paid") PAID,
    @JsonProperty("shipped") SHIPPED,
    @JsonProperty("received") RECEIVED,
    @JsonProperty("cancelled") CANCELLED,
    @JsonProperty("refunded") REFUNDED
}
