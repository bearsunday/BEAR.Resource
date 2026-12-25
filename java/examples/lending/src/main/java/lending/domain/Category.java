package lending.domain;

import com.fasterxml.jackson.annotation.JsonProperty;

public enum Category {
    @JsonProperty("audio_visual") AUDIO_VISUAL,
    @JsonProperty("event") EVENT,
    @JsonProperty("craft") CRAFT,
    @JsonProperty("outdoor") OUTDOOR
}
