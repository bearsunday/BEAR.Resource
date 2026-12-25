package bear.resource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** The href of a {@link Link}: a resource and the names of the parameters it takes, {@code app://self/todos{?listId,page}}. */
public record LinkTemplate(String base, List<String> names) {
    private static final Pattern HREF = Pattern.compile("([^{}?#]+)(?:\\{\\?([A-Za-z0-9_]+(?:,[A-Za-z0-9_]+)*)})?");

    public static LinkTemplate parse(String href) {
        var matcher = HREF.matcher(href);
        if (!matcher.matches()) {
            throw new LinkException("Not a link href: " + href);
        }

        return new LinkTemplate(matcher.group(1), matcher.group(2) == null ? List.of() : List.of(matcher.group(2).split(",")));
    }

    /** A name without a value is left out, as RFC 6570 does. */
    public AppUri expand(Map<String, Object> values) {
        var query = new java.util.LinkedHashMap<String, String>();
        for (var name : names) {
            var value = values.get(name);
            if (value != null) {
                query.put(name, value.toString());
            }
        }

        return AppUri.parse(base).withQuery(query);
    }

    /** The names that have no value, which the client has to supply. */
    public List<String> missing(Map<String, Object> values) {
        var missing = new ArrayList<>(names);
        missing.removeIf(name -> values.get(name) != null);

        return missing;
    }
}
