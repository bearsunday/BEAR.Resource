package bear.resource;

import java.util.Locale;
import java.util.Map;

/** One link to follow, written {@code self:rel?query} in the {@code #link=} fragment of a URI. */
public record LinkStep(Type type, String rel, Map<String, String> query) {
    /** What becomes of the linked resource. */
    public enum Type {
        /** It is the answer. */
        SELF,
        /** It is added to the body under its rel. */
        NEW,
        /** Every link of the named tree is added to each row, and to the rows of what it leads to. */
        CRAWL
    }

    @Override
    public String toString() {
        return type.name().toLowerCase(Locale.ROOT) + ':' + rel;
    }
}
