package bear.resource;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * A resource and the parameters it takes: {@code app://self/todos{?listId,page}} or {@code app://self/posts?authorId={id}}.
 * A parameter that is a list has a star, {@code {?tags*}}, and expands to {@code tags=a&tags=b}, as in RFC 6570.
 * One of records has a number for each row, {@code guests[0][name]=Ann}, which RFC 6570 does not know.
 *
 * @param variables the parameters filled from a value, each with the name of the value
 * @param constants the parameters that are the same for every request
 * @param lists the names of the variables with a star
 */
public record LinkTemplate(String base, Map<String, String> variables, Map<String, Object> constants, Set<String> lists) {
    private static final Pattern HREF = Pattern.compile("([^{}?#]+)(?:\\?([^{}?#]+(?:\\{\\w+}[^{}?#]*)*))?(?:\\{([?&])(\\w+\\*?(?:,\\w+\\*?)*)})?");
    private static final Pattern VARIABLE = Pattern.compile("\\{(\\w+)}");

    public LinkTemplate {
        variables = Collections.unmodifiableMap(new LinkedHashMap<>(variables));
        constants = Collections.unmodifiableMap(new LinkedHashMap<>(constants));
        lists = Set.copyOf(lists);
    }

    public static LinkTemplate parse(String href) {
        var matcher = HREF.matcher(href);
        if (!matcher.matches() || matcher.group(3) != null && matcher.group(3).equals("&") == (matcher.group(2) == null)) {
            throw new LinkException("Not a link href: " + href);
        }

        var variables = new LinkedHashMap<String, String>();
        var constants = new ArrayList<String>();
        var lists = new HashSet<String>();
        for (var pair : matcher.group(2) == null ? new String[0] : matcher.group(2).split("&")) {
            var nameAndValue = pair.split("=", 2);
            var value = nameAndValue.length == 2 ? nameAndValue[1] : "";
            var variable = VARIABLE.matcher(value);
            if (variable.matches()) {
                variables.put(nameAndValue[0], variable.group(1));
            } else if (value.contains("{")) {
                throw new LinkException("A parameter is one value or a constant: " + href);
            } else {
                constants.add(pair);
            }
        }

        for (var name : matcher.group(4) == null ? new String[0] : matcher.group(4).split(",")) {
            var plain = name.replace("*", "");
            variables.put(plain, plain);
            if (!plain.equals(name)) {
                lists.add(plain);
            }
        }

        var fixed = constants.isEmpty() ? Map.<String, Object>of() : AppUri.parse("app://self/?" + String.join("&", constants)).query();

        return new LinkTemplate(matcher.group(1), variables, fixed, lists);
    }

    /** The names of the parameters the resource is requested with. */
    public List<String> names() {
        var names = new ArrayList<>(constants.keySet());
        names.addAll(variables.keySet());

        return names;
    }

    /** A name without a value is left out, as RFC 6570 does. */
    public AppUri expand(Map<String, Object> values) {
        return expand(values, Map.of());
    }

    /**
     * What was chosen takes the place of the value of the state, where the template has it. The rest is added.
     *
     * @param chosen by the name of the parameter, not of the variable
     */
    AppUri expand(Map<String, Object> values, Map<String, ? extends @Nullable Object> chosen) {
        var query = new LinkedHashMap<String, @Nullable Object>(constants);
        variables.forEach((name, variable) -> {
            if (chosen.containsKey(name)) {
                query.put(name, chosen.get(name));
                return;
            }

            var value = values.get(variable);
            if (value instanceof Collection<?> && !lists.contains(name)) {
                throw new LinkException("%s of %s is a list, which only {?%s*} takes".formatted(variable, base, variable));
            }

            if (value != null) {
                query.put(name, value);
            }
        });

        return AppUri.parse(base).withQuery(query).withQuery(chosen);
    }

    /** The parameters that have no value, which the client has to supply. */
    public List<String> missing(Map<String, Object> values) {
        return variables.entrySet().stream().filter(entry -> values.get(entry.getValue()) == null).map(Map.Entry::getKey).toList();
    }
}
