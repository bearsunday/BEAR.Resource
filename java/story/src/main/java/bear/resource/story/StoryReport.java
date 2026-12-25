package bear.resource.story;

import bear.resource.AppUri;
import bear.resource.LinkStep;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.select.NodeVisitor;
import tools.jackson.databind.json.JsonMapper;

/**
 * What is known of one story after a run.
 *
 * @param failures how the story failed, or null when no test ran it
 * @param isCompared whether the body was compared: a page has none
 * @param tree the tree of this run, or the golden when no test made one
 */
record StoryReport(
        Story story,
        List<Rules.Rule> rules,
        @Nullable String failures,
        boolean isCompared,
        String tree,
        String httpLog,
        String htmlLog,
        List<Step> steps,
        List<Screen> screens) {
    private static final Pattern PAGE = Pattern.compile("(?m)^[├└]── resource_request \\S+ '[a-z][a-z0-9+.-]*://[^/']+([^?#']*)");
    private static final String BLOCKS = "address article aside blockquote dd div dl dt fieldset figure footer form h1 h2 h3 h4 h5 h6 header hr li main nav ol p pre section table tr ul label button";

    /**
     * What the user did to leave a screen.
     *
     * @param label the words on the link or the button
     * @param inputs what was entered, by the label of the field
     */
    record Step(String rel, String label, Map<String, String> inputs) {
    }

    /**
     * What the user saw.
     *
     * @param number the step that led here; 0 is the start
     * @param state the state of the ALPS profile
     */
    record Screen(int number, @Nullable String state, String path, int code, String uri, String html) {
        String file() {
            return "%02d.png".formatted(number + 1);
        }

        /** The words on the screen, one block a line, with what the fields hold. */
        String words() {
            return visibleText(html);
        }

        /** What the page calls itself. */
        String heading() {
            var page = Jsoup.parse(html);
            var heading = page.selectFirst("h1");

            return heading == null ? page.title() : heading.text();
        }

        /** How the page shows a value, or nothing: the class of an element is the name of what it holds. */
        String shown(String name) {
            var found = Jsoup.parse(html).select("[class~=^" + Pattern.quote(name) + "$]:not(input, select, textarea, [hidden])");

            return found.size() == 1 ? found.text() : "";
        }
    }

    boolean failed() {
        return failures != null && !failures.isEmpty();
    }

    boolean passed() {
        return failures != null && failures.isEmpty();
    }

    String slug() {
        return story.slug();
    }

    static StoryReport of(Story story, List<Rules.Rule> rules, @Nullable String failures, boolean isCompared, String tree, String httpLog, String htmlLog, Map<String, String> states) {
        var links = AppUri.parse(story.uri()).links();
        var pages = answers(htmlLog);
        var steps = new ArrayList<Step>();
        var from = 0;
        for (int i = 0; i < links.size(); i++) {
            steps.add(step(links.get(i), from < pages.size() && pages.get(from).isHtml() ? pages.get(from).body() : ""));
            // The user looks at what a new link leads to, and goes on from where the link is
            from = links.get(i).type() == LinkStep.Type.NEW ? from : i + 1;
        }

        var screens = new ArrayList<Screen>();
        for (int i = 0; i < pages.size(); i++) {
            var page = pages.get(i);
            if (page.isHtml()) {
                screens.add(new Screen(i, states.get(page.uri().getPath()), page.uri().getPath(), page.code(), page.uri().toString(), page.body()));
            }
        }

        return new StoryReport(story, rules, failures, isCompared, tree, httpLog, htmlLog, steps, screens);
    }

    /** The answers the story stops at: a redirect the runner follows by itself is not one. */
    static List<HttpLog.Exchange> answers(String log) {
        var exchanges = HttpLog.read(log);
        var answers = new ArrayList<HttpLog.Exchange>();
        for (int i = 0; i < exchanges.size(); i++) {
            if (i + 1 == exchanges.size() || !exchanges.get(i).leadsTo(exchanges.get(i + 1))) {
                answers.add(exchanges.get(i));
            }
        }

        return answers;
    }

    /** The state behind each path, as the links of the pages of a story tell it. */
    static Map<String, String> states(String htmlLog, AlpsProfile alps) {
        var states = new LinkedHashMap<String, String>();
        for (var page : answers(htmlLog)) {
            for (var link : page.isHtml() ? Jsoup.parse(page.body()).select("a[href]") : List.<Element>of()) {
                for (var name : link.classNames()) {
                    var state = alps.returns(name);
                    if (state != null) {
                        states.putIfAbsent(link.attr("href").replaceAll("[?#].*", ""), state);
                    }
                }
            }
        }

        return states;
    }

    /** The paths the story went through, as the tree tells them, or the screens where there is none; the last is where it ended. */
    List<String> paths() {
        var paths = new ArrayList<String>();
        if (tree.startsWith("link_request ")) {
            PAGE.matcher(tree).results().map(match -> match.group(1)).forEach(path -> add(paths, path));
        } else {
            screens.forEach(screen -> add(paths, screen.path()));
        }

        if (paths.isEmpty() || !paths.getLast().equals(story.path())) {
            paths.add(story.path());
        }

        if (paths.size() == 1 && !steps.isEmpty()) {
            paths.addFirst(AppUri.parse(story.uri()).path());
        }

        return paths;
    }

    private static void add(List<String> paths, String path) {
        if (paths.isEmpty() || !paths.getLast().equals(path)) {
            paths.add(path);
        }
    }

    /** The values the row compares with the body. */
    Map<String, String> checks() {
        var checks = new LinkedHashMap<String, String>();
        story.body().forEach((name, value) -> checks.put(name, value instanceof String text ? text : JsonMapper.shared().writeValueAsString(value)));

        return checks;
    }

    /** Finds what the user touched on the page: the link or the form that holds the ids the story gives. */
    private static Step step(LinkStep link, String html) {
        var query = texts(link.query());
        var inputs = new LinkedHashMap<>(query);
        var touched = PageLinks.meant(PageLinks.offered(link.rel(), Jsoup.parse(html)), query);
        if (touched == null) {
            return new Step(link.rel(), "", inputs);
        }

        inputs.entrySet().removeIf(entry -> PageLinks.holds(touched, entry.getKey(), entry.getValue()));
        var button = touched.nameIs("form") ? touched.selectFirst("button, input[type=submit]") : touched;
        var label = button == null ? "" : button.text().isEmpty() ? button.attr("value") : button.text();
        var row = touched.nameIs("form") ? touched.closest("li, tr") : null;
        var name = row == null ? null : row.selectFirst("a");
        var named = new LinkedHashMap<String, String>();
        inputs.forEach((field, value) -> named.put(label(touched, field), value));

        return new Step(link.rel(), name == null ? label : name.text() + " / " + label, named);
    }

    private static String label(Element form, String field) {
        for (var control : form.select("input, select, textarea")) {
            if (!control.attr("name").equals(field)) {
                continue;
            }

            var label = control.closest("label");
            var legend = control.closest("fieldset") == null ? null : control.closest("fieldset").selectFirst("legend");
            // The label of a radio button is one of the values
            var name = control.attr("type").equals("radio") ? legend == null ? "" : legend.text() : label == null ? "" : label.ownText().strip();

            return name.isEmpty() ? field : name;
        }

        return field;
    }

    /** The words on a page, one block a line, with what the fields hold. */
    static String visibleText(String html) {
        var text = new StringBuilder();
        var body = Jsoup.parse(html).body();
        body.select("[hidden], script, style, template, input[type=hidden]").remove();
        body.traverse(new NodeVisitor() {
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
                    breakLine(element);
                }
            }

            private void breakLine(Element element) {
                if (List.of(BLOCKS.split(" ")).contains(element.normalName()) || element.nameIs("br")) {
                    text.append('\n');
                }
            }
        });

        return text.toString().lines().map(line -> line.strip().replaceAll("\\s+", " ")).filter(line -> !line.isEmpty())
                .reduce((above, below) -> above + '\n' + below).orElse("");
    }

    /** What a reader sees of the parameters: a list on one line. */
    static Map<String, String> texts(Map<String, Object> query) {
        var texts = new LinkedHashMap<String, String>();
        query.forEach((name, value) -> texts.put(name, value instanceof Collection<?> list
                ? list.stream().map(String::valueOf).collect(Collectors.joining(", ")) : value.toString()));

        return texts;
    }
}
