package clinic.domain;

import com.fasterxml.jackson.annotation.JsonProperty;

public enum BookingStatus {
    @JsonProperty("booked") BOOKED,
    @JsonProperty("arrived") ARRIVED,
    @JsonProperty("finished") FINISHED,
    @JsonProperty("cancelled") CANCELLED
}
