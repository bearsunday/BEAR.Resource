package bear.resource;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Collects the names and values of a request by parameter. {@code tags=a&tags=b}, {@code tags[]=a} and {@code tags[0]=a}
 * are a list; {@code guests[0][name]=Ann} is a list of rows, and the names of a row are read as those of a request.
 */
final class Fields {
    private static final Pattern ITEM = Pattern.compile("(.+?)\\[(\\d*)](.*)");
    private static final Pattern COLUMN = Pattern.compile("\\[(?!\\d*])([^\\[\\]]+)](.*)");

    private final Map<String, Object> values = new LinkedHashMap<>();
    private final Map<String, Fields> rows = new HashMap<>();

    /** The texts, the lists and the rows of these values. A null is left out. */
    static Map<String, Object> read(Map<?, ? extends @Nullable Object> values) {
        var fields = new Fields();
        values.forEach((name, value) -> fields.add(String.valueOf(name), value));

        return fields.read();
    }

    void add(String name, @Nullable Object value) {
        if (value == null) {
            return;
        }

        var item = ITEM.matcher(name);
        if (!item.matches()) {
            put(name, value instanceof Collection<?> list ? items(name, list) : value.toString());

            return;
        }

        var list = item.group(1);
        var rest = item.group(3);
        var column = COLUMN.matcher(rest);
        if (column.matches()) {
            if (item.group(2).isEmpty()) {
                throw new ResourceException(400, "The field " + name + " needs the number of its row, as in " + list + "[0]" + rest);
            }

            row(list, item.group(2)).add(column.group(1) + column.group(2), value);
        } else if (rest.isEmpty()) {
            put(list, items(list, value instanceof Collection<?> several ? several : List.of(value)));
        } else if (rest.startsWith("[")) {
            add(list + rest, value);
        } else {
            put(name, value.toString());
        }
    }

    private Fields row(String list, String number) {
        return rows.computeIfAbsent(list + '[' + number + ']', key -> {
            var row = new Fields();
            put(list, List.of(row));

            return row;
        });
    }

    private void put(String name, Object value) {
        values.merge(name, value, (first, second) -> {
            var all = new ArrayList<>(list(first));
            all.addAll(list(second));

            return all;
        });
    }

    private static List<Object> items(String name, Collection<?> list) {
        var items = new ArrayList<Object>();
        for (var item : list) {
            items.add(switch (item) {
                case null -> throw new ResourceException(400, "The list " + name + " has a null");
                case Map<?, ?> row -> read(row);
                case Record row -> read(BodyValues.of(row));
                default -> item.toString();
            });
        }

        return items;
    }

    Map<String, Object> read() {
        var read = new LinkedHashMap<String, Object>();
        values.forEach((name, value) -> read.put(name, value instanceof List<?> list
                ? list.stream().map(item -> item instanceof Fields row ? row.read() : (Object) item).toList() : value));

        return Collections.unmodifiableMap(read);
    }

    /** The values of a parameter: those of a list, or the one text. */
    @SuppressWarnings("unchecked")
    static List<Object> list(Object value) {
        return value instanceof List<?> list ? (List<Object>) list : List.of(value);
    }

    /** The names and texts these values are sent as. What has no text, as an empty list, is not there. */
    static List<Map.Entry<String, String>> texts(Map<String, Object> values) {
        var texts = new ArrayList<Map.Entry<String, String>>();
        values.forEach((name, value) -> addTexts(texts, name, value));

        return texts;
    }

    private static void addTexts(List<Map.Entry<String, String>> texts, String name, Object value) {
        var items = list(value);
        for (var i = 0; i < items.size(); i++) {
            if (items.get(i) instanceof Map<?, ?> row) {
                var place = name + '[' + i + ']';
                row.forEach((column, cell) -> addTexts(texts, place + '[' + column + ']', cell));
            } else {
                texts.add(Map.entry(name, (String) items.get(i)));
            }
        }
    }
}
