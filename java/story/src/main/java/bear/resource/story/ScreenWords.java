package bear.resource.story;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.select.Elements;
import org.jsoup.select.NodeVisitor;

/** The words on a page, one block a line, with what the fields hold. */
final class ScreenWords implements NodeVisitor {
    private static final List<String> BLOCKS = List.of(("address article aside blockquote dd div dl dt fieldset figure footer form h1 h2 h3 h4 h5 h6 header hr li main nav ol p pre "
            + "section table tr ul label button br").split(" "));
    private static final Pattern NO_PAGE = Pattern.compile("(?i)#.*|(?!https?:)[a-z][a-z0-9+.-]*:.*");
    private static final Pattern THIS_SERVER = Pattern.compile("^" + HttpLog.HOST + "(?=/)");
    private static final Pattern SESSION = Pattern.compile("(?i);jsessionid=[^?#]*");
    private static final Pattern SECRET = Pattern.compile("(?i)([?&][^=&#]*(?:token|csrf|secret|passw)[^=&#]*=)[^&#]*");

    /** An id or a moment to the second: nobody reads it, and it is often another one in the next run. */
    private static final Pattern LONG = Pattern.compile("(?i)[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}|\\d{4}-\\d\\d-\\d\\dT\\d\\d(:|%3A)\\d\\d[^?&#/]*");
    private static final Pattern NOT_ASCII = Pattern.compile("(%[89a-fA-F][0-9a-fA-F])+");

    private final StringBuilder text = new StringBuilder();
    private final boolean withAddresses;

    private ScreenWords(boolean withAddresses) {
        this.withAddresses = withAddresses;
    }

    /** The header, the footer or the menu of the site, beside what the page is about. */
    record Part(String tag, String words) {
    }

    /** The words alone. */
    static String of(String html) {
        return words(parse(html, ""), false);
    }

    /**
     * The words, with where each link leads in parentheses. A row of a list does not tell it: every row would say the same
     * with another id.
     *
     * @param uri of the page
     * @param known the parts around the page to leave out
     */
    static String told(String html, String uri, Collection<Part> known) {
        var page = parse(html, uri);
        partsOf(page).stream().filter(part -> known.contains(part(part))).toList().forEach(Node::remove);

        return words(page, true);
    }

    /** Whether the lines stand on the page one after the other: with the addresses or without, and with what is around the page or without. */
    static boolean has(String html, String uri, String lines) {
        var page = parse(html, uri);
        var bare = page.clone();
        partsOf(bare).remove();

        return Stream.of(page, bare).anyMatch(each -> Stream.of(true, false)
                .anyMatch(withAddresses -> ('\n' + words(each, withAddresses) + '\n').contains('\n' + lines.strip() + '\n')));
    }

    static List<Part> around(String html, String uri) {
        return partsOf(parse(html, uri)).stream().map(ScreenWords::part).filter(part -> !part.words().isEmpty()).toList();
    }

    private static Document parse(String html, String uri) {
        var page = Jsoup.parse(html, uri);
        page.body().select("[hidden], script, style, template, input[type=hidden]").remove();

        return page;
    }

    private static Elements partsOf(Document page) {
        return page.select("body > header, body > nav, body > footer");
    }

    private static Part part(Element element) {
        return new Part(element.normalName(), words(element, true));
    }

    private static String words(Element element, boolean withAddresses) {
        var words = new ScreenWords(withAddresses);
        (element instanceof Document page ? page.body() : element).traverse(words);

        return String.join("\n", words.text.toString().lines().map(line -> line.strip().replaceAll("\\s+", " ")).filter(line -> !line.isEmpty()).toList());
    }

    @Override
    public void head(Node node, int depth) {
        if (node instanceof TextNode words) {
            text.append(words.text());
        } else if (node instanceof Element element) {
            breakLine(element);
            if (element.nameIs("input") && List.of("radio", "checkbox").contains(element.attr("type"))) {
                // The label tells the value; that it cannot be chosen is told by nothing else
                text.append(element.hasAttr("disabled") ? " [-] " : element.hasAttr("checked") ? " [*] " : " [ ] ");
            } else if (element.nameIs("input") && !element.attr("type").equals("file")) {
                text.append(" [").append(element.attr("value")).append(']');
            } else if (element.nameIs("option")) {
                text.append(element.hasAttr("selected") ? "* " : " ");
            }
        }
    }

    @Override
    public void tail(Node node, int depth) {
        if (node instanceof Element element) {
            if (withAddresses && element.nameIs("a") && (element.closest("li, tr") == null || element.closest("nav") != null)) {
                var address = address(element);
                text.append(address.isEmpty() ? "" : " (" + address + ")");
            }

            breakLine(element);
        }
    }

    private void breakLine(Element element) {
        if (BLOCKS.contains(element.normalName())) {
            text.append('\n');
        }
    }

    /** Where a link leads, without what another run gives another value; nothing when it leads to no other page. */
    private static String address(Element link) {
        var href = link.attr("href").strip();
        if (href.isEmpty() || NO_PAGE.matcher(href).matches()) {
            return "";
        }

        var url = link.absUrl("href").isEmpty() ? href : link.absUrl("href");
        url = SESSION.matcher(THIS_SERVER.matcher(url).replaceFirst("")).replaceFirst("");
        url = LONG.matcher(SECRET.matcher(url).replaceAll("$1***")).replaceAll("…");

        return NOT_ASCII.matcher(url).replaceAll(bytes -> URLDecoder.decode(bytes.group(), StandardCharsets.UTF_8));
    }
}
