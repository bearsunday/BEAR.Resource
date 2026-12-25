package bear.resource.story;

import java.util.Collection;
import java.util.List;
import java.util.Locale;

/** The names whose values no record of a story may keep. */
final class Hidden {
    private final List<String> names;

    Hidden(Collection<String> names) {
        this.names = names.stream().map(Hidden::plain).toList();
    }

    /** Whether the name has one of them in it, in any case, without its {@code _} and {@code -}: birthDate is in partner_birth_date. */
    boolean has(String name) {
        var plain = plain(name);

        return names.stream().anyMatch(plain::contains);
    }

    private static String plain(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("[_-]", "");
    }
}
