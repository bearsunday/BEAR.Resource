package shopper;

import tools.jackson.databind.JsonNode;

/** The server did not do it, and says why. */
public final class Refused extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final int code;

    Refused(int code, JsonNode body) {
        super(code + " " + body.path("message").asString(""));
        this.code = code;
    }

    public int code() {
        return code;
    }
}
