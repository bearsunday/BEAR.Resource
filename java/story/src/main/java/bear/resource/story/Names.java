package bear.resource.story;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** The names of the values of something, each with the names inside it: none for a value, and for what is not described further. */
final class Names extends LinkedHashMap<String, Names> {
    private static final long serialVersionUID = 1L;

    /** A name that is there twice, as beside a list and in its items, holds what either does. */
    void add(String name, Names inside) {
        computeIfAbsent(name, key -> new Names()).addAll(inside);
    }

    void addAll(Names others) {
        others.forEach(this::add);
    }

    Set<String> all() {
        var all = new TreeSet<>(keySet());
        values().forEach(inside -> all.addAll(inside.all()));

        return all;
    }

    /** The values that are nowhere in the others. A list or an object only holds its values, and need not have the same name. */
    List<String> missingIn(Names others) {
        var there = others.all();
        var missing = new TreeSet<String>();
        forEach((name, inside) -> {
            if (!inside.isEmpty()) {
                missing.addAll(inside.missingIn(others));
            } else if (!there.contains(name)) {
                missing.add(name);
            }
        });

        return List.copyOf(missing);
    }

    /** The same, but closed where the design names the list and nothing of what is in it. */
    Names asFarAs(Names design) {
        var there = design.all();
        var closed = design.closed();
        var names = new Names();
        forEach((name, inside) -> names.add(name,
                closed.contains(name) && inside.all().stream().noneMatch(there::contains) ? new Names() : inside.asFarAs(design)));

        return names;
    }

    private Set<String> closed() {
        var closed = new TreeSet<String>();
        forEach((name, inside) -> closed.addAll(inside.isEmpty() ? Set.of(name) : inside.closed()));

        return closed;
    }
}
