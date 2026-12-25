package bear.resource.story;

import java.util.List;
import java.util.regex.Pattern;
import org.commonmark.ext.front.matter.YamlFrontMatterExtension;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;

/** The Markdown of the Story Docs as pages a browser opens without a server. */
final class Html {
    private static final List<org.commonmark.Extension> EXTENSIONS = List.of(TablesExtension.create(), YamlFrontMatterExtension.create());
    private static final Parser PARSER = Parser.builder().extensions(EXTENSIONS).build();
    private static final HtmlRenderer RENDERER = HtmlRenderer.builder().extensions(EXTENSIONS).percentEncodeUrls(true).build();
    private static final Pattern PAGE_LINK = Pattern.compile("(<a href=\"[^\":]+)\\.md([\"#])");

    private Html() {
    }

    static String page(String title, String language, String css, String markdown) {
        var body = PAGE_LINK.matcher(RENDERER.render(PARSER.parse(markdown))).replaceAll("$1.html$2");

        return """
                <!DOCTYPE html>
                <html lang="%s">
                <head><meta charset="utf-8"><meta name="viewport" content="width=device-width"><title>%s</title><style>
                %s</style></head>
                <body>
                %s</body>
                </html>
                """.formatted(language, escape(title), css, body);
    }

    static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
