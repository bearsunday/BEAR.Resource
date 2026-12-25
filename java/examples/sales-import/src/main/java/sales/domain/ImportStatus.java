package sales.domain;

import com.fasterxml.jackson.annotation.JsonProperty;

public enum ImportStatus {
    @JsonProperty("waiting") WAITING,
    @JsonProperty("running") RUNNING,
    @JsonProperty("finished") FINISHED
}
