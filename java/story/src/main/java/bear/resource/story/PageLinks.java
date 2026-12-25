package bear.resource.story;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

/** The links and the forms of a page, by the rel they have as a class. */
final class PageLinks {
    private static final Pattern ID = Pattern.compile("(?i:(?:^|[_-])(?:id|uuid|slug))$|(?<=[a-z0-9])(?:I[dD]|Uuid|UUID|Slug)$");
    private static final Pattern NUMBER = Pattern.compile("\\d+|[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}");

    private PageLinks() {
    }

    static List<Element> offered(String rel, Document page) {
        return page.select("a[href], area[href], link[href], form").stream()
                .filter(element -> element.hasClass(rel) || List.of(element.attr("rel").split("\\s+")).contains(rel)).toList();
    }

    /**
     * What the user means, of the elements with a rel.
     *
     * @param isRow whether its path tells it from others
     * @param isNamed whether what the story names is on no other path
     * @param isTold whether any value of the story is on no other path
     */
    record Meant(Element element, boolean isRow, boolean isNamed, boolean isTold) {
        /** Whether the link has the value already. A path does not say that its 1 is a page, so that is sent too. */
        boolean has(String name, String value) {
            return holds(element, name, value) || isRow && !isNamed && isInPath(element, value);
        }

        /** Whether the value was meant for another link: for another part of the path, or for a row that is not there. */
        boolean isForAnother(String name, String value) {
            return !has(name, value) && (part(element, name, value) == Part.OTHER || isRow && !isTold);
        }
    }

    /** The one that holds the most of the values the story gives, as the row of a list does. */
    static @Nullable Meant meant(List<Element> offered, Map<String, ?> values) {
        @Nullable Element meant = null;
        for (var element : offered) {
            if (meant == null || named(element, values) > named(meant, values)
                    || named(element, values) == named(meant, values) && inPath(element, values) > inPath(meant, values)) {
                meant = element;
            }
        }

        if (meant == null) {
            return null;
        }

        var one = meant;
        var others = offered.stream().filter(element -> !path(element).equals(path(one))).toList();
        var isNamed = others.stream().allMatch(other -> named(other, values) < named(one, values));

        return new Meant(one, !others.isEmpty(), isNamed,
                isNamed || others.stream().allMatch(other -> named(other, values) < named(one, values) || inPath(other, values) < inPath(one, values)));
    }

    private static long named(Element element, Map<String, ?> values) {
        return values.entrySet().stream().filter(value -> holds(element, value.getKey(), value.getValue().toString())).count();
    }

    private static long inPath(Element element, Map<String, ?> values) {
        return values.values().stream().filter(value -> isInPath(element, value.toString())).count();
    }

    /** Whether the page has filled in the value already: in the path, in the query or in a hidden field. */
    private static boolean holds(Element element, String name, String value) {
        return part(element, name, value) == Part.SAME
                || element.nameIs("form") && element.select("input[type=hidden]").stream().anyMatch(input -> input.attr("name").equals(name) && input.attr("value").equals(value))
                || !element.nameIs("form") && ("&" + address(element).replaceFirst("^[^?]*\\?", "") + "&").contains("&" + name + "=" + value + "&");
    }

    private static boolean isInPath(Element element, String value) {
        return parts(element).contains(value);
    }

    /** What the path has for a name: its value, another one, or nothing that could be it. */
    private enum Part {
        SAME, OTHER, NONE
    }

    /**
     * Reads a path as {@code /notes/7/delete} is written: a noteId or a note is after the notes. The name of an id with no
     * such word before it may be any part.
     */
    private static Part part(Element element, String name, String value) {
        var parts = parts(element);
        var isId = ID.matcher(name).find();
        var word = plain(ID.matcher(name).replaceFirst(""));
        var after = word.isEmpty() ? -1 : IntStream.range(0, parts.size())
                .filter(at -> List.of(word, word + "s", word + "es", word.replaceFirst("y$", "ies")).contains(plain(parts.get(at)))).findFirst().orElse(-1);
        var rest = parts.subList(after + 1, parts.size());
        if (after < 0 && !isId || rest.isEmpty()) {
            return Part.NONE;
        }

        if (rest.contains(value)) {
            return Part.SAME;
        }

        var hasNumber = rest.stream().anyMatch(part -> NUMBER.matcher(part).matches());

        return hasNumber || isId && (after >= 0 || word.isEmpty() && rest.size() > 1) ? Part.OTHER : Part.NONE;
    }

    private static List<String> parts(Element element) {
        return Stream.of(path(element).split("/")).filter(part -> !part.isEmpty())
                .map(part -> URLDecoder.decode(part.replace("+", "%2B"), StandardCharsets.UTF_8)).toList();
    }

    private static String plain(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("[_-]", "");
    }

    private static String path(Element element) {
        return address(element).replaceFirst("[?#].*", "");
    }

    /** Nothing for a form that posts to the address of its own page. */
    static String address(Element element) {
        return element.attr(element.nameIs("form") ? "action" : "href");
    }

    /** An address of a page as a browser reads it, without the fragment. */
    static String resolved(URI page, String href) {
        var address = href.split("#", 2)[0];
        var query = address.indexOf('?') < 0 ? "" : address.substring(address.indexOf('?'));
        var path = address.substring(0, address.length() - query.length());
        // java.net.URI reads an address without a path in its own way
        if (path.isEmpty()) {
            var own = page.toString().replaceFirst("#.*", "");

            return query.isEmpty() ? own : own.replaceFirst("\\?.*", "") + query;
        }

        if (path.startsWith("/") && !path.startsWith("//")) {
            return page.getScheme() + "://" + page.getRawAuthority() + address;
        }

        return page.resolve(path) + query;
    }
}
