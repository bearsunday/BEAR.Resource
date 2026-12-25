package bear.resource;

import java.util.Map;

/** One link to follow, written {@code self:rel?query} in the {@code #link=} fragment of a URI. */
public record LinkStep(String rel, Map<String, String> query) {
    @Override
    public String toString() {
        return "self:" + rel;
    }
}
