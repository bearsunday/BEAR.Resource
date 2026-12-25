package bear.resource.story;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

/** The links and the forms of a page, by the rel they have as a class. */
final class PageLinks {
    private PageLinks() {
    }

    static List<Element> offered(String rel, Document page) {
        return page.select("a[href], area[href], link[href], form").stream()
                .filter(element -> element.hasClass(rel) || List.of(element.attr("rel").split("\\s+")).contains(rel)).toList();
    }

    /** The one the user means: it holds the most of the values the story gives, as the row of a list does. */
    static @Nullable Element meant(List<Element> offered, Map<String, ?> values) {
        @Nullable Element meant = null;
        var most = -1L;
        for (var element : offered) {
            var held = values.entrySet().stream().filter(value -> holds(element, value.getKey(), value.getValue().toString())).count();
            if (held > most) {
                meant = element;
                most = held;
            }
        }

        return meant;
    }

    /** Whether the page has filled in the value already: in the path, in the query or in a hidden field. */
    static boolean holds(Element element, String name, String value) {
        return isInPath(element, value)
                || element.nameIs("form") && element.select("input[type=hidden]").stream().anyMatch(input -> input.attr("name").equals(name) && input.attr("value").equals(value))
                || !element.nameIs("form") && ("&" + address(element).replaceFirst("^[^?]*\\?", "") + "&").contains("&" + name + "=" + value + "&");
    }

    /** Whether it is a part of the path, as the 7 of {@code /notes/7/delete} is. The path does not tell its name. */
    static boolean isInPath(Element element, String value) {
        return !value.isEmpty() && Stream.of(path(element).split("/")).anyMatch(part -> URLDecoder.decode(part.replace("+", "%2B"), StandardCharsets.UTF_8).equals(value));
    }

    static String path(Element element) {
        return address(element).replaceFirst("[?#].*", "");
    }

    /** Nothing for a form that posts to the address of its own page. */
    static String address(Element element) {
        return element.attr(element.nameIs("form") ? "action" : "href");
    }
}
