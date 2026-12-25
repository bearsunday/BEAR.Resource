package bear.resource.story;

import bear.resource.AppUri;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * The pages of the Story Docs in Markdown: the index and a page of each story as BEAR.DevTools has them, and the page of the
 * rules, which it does not have.
 *
 * <p>They are read as differences in Git, so a line holds one thing and nothing is numbered by its place.
 */
final class StoryPages {
    static final String SCREENS = "screens";

    /** What is in every page, and tells it from a file of someone else. */
    static final String MARK = "generator: bear-story-docs";

    private final Rules rules;
    private final List<StoryReport> reports;
    private final AlpsProfile alps;
    private final @Nullable List<AlpsContract.Told> differences;
    private final boolean forBrowser;

    /** The words on the button of each transition, for the stories no screen offers it to. */
    private final Map<String, String> buttons = new LinkedHashMap<>();

    /** What the page a story starts at calls itself, by its URI: a story of the API alone starts at the same data. */
    private final Map<String, String> starts = new LinkedHashMap<>();

    /** What is around most of the pages of an actor, as the header is. It is told once, and not again with each screen. */
    private final Map<@Nullable Integer, List<ScreenWords.Part>> everywhere = new LinkedHashMap<>();

    record Page(String title, String markdown) {
    }

    /**
     * @param differences between the design and the application, or null when no test compared them
     * @param forBrowser with the pictures and the logs. Without them the pages are what is kept in Git: a picture is not read
     *     as a difference, and a log says again, in every page, what the words of the screens say once.
     */
    StoryPages(Rules rules, List<StoryReport> reports, AlpsProfile alps, @Nullable List<AlpsContract.Told> differences, boolean forBrowser) {
        this.rules = rules;
        this.reports = reports;
        this.alps = alps;
        this.differences = differences;
        this.forBrowser = forBrowser;
        for (var report : reports) {
            report.steps().stream().filter(step -> !step.label().isEmpty() && !alps.isSafe(step.rel()))
                    .forEach(step -> buttons.putIfAbsent(step.rel(), step.label().substring(step.label().lastIndexOf(" / ") + 1).replaceFirst("^/ ", "")));
            if (!report.screens().isEmpty() && report.screens().getFirst().number() == 0) {
                starts.putIfAbsent(start(report), report.screens().getFirst().heading());
            }
        }

        var screens = new LinkedHashMap<@Nullable Integer, List<StoryReport.Screen>>();
        reports.forEach(report -> screens.computeIfAbsent(report.story().actor(), actor -> new ArrayList<>()).addAll(report.screens()));
        screens.forEach((actor, seen) -> {
            var times = new LinkedHashMap<ScreenWords.Part, Integer>();
            seen.forEach(screen -> screen.around().stream().distinct().forEach(part -> times.merge(part, 1, Integer::sum)));
            everywhere.put(actor, times.keySet().stream().filter(part -> times.get(part) * 2 > seen.size()).toList());
        });
    }

    private static String start(StoryReport report) {
        return report.story().uri().replaceFirst("#.*", "");
    }

    Map<String, Page> render() {
        var pages = new LinkedHashMap<String, Page>();
        pages.put("index", page("Story Docs", index()));
        pages.put("rules", page(say("Rules", "決まり"), rulesPage()));
        for (var report : reports) {
            if (pages.put(report.slug(), page(report.story().name(), storyPage(report))) != null) {
                throw new IllegalStateException("Two pages would be named " + report.slug());
            }
        }

        return pages;
    }

    /** One line for each thing to look at. */
    String summary() {
        return """
                %d rules: %d with a story, %d with a test alone, %d with nothing
                %d stories: %d passed, %d failed, %d not run, %d under no rule
                %d of %d transitions not followed""".formatted(
                rules.all().size(), told().size(), tested().size(), unchecked().size(),
                reports.size(), reports.stream().filter(StoryReport::passed).count(), failed().size(), notRun().size(), unruled().size(),
                unfollowed().size(), alps.transitions().size())
                + (differences == null ? "" : "\n%d not as the design says, %d of them not settled".formatted(
                        differences.size(), differences.stream().filter(it -> it.reason().isEmpty()).count()));
    }

    private String say(String english, String japanese) {
        return rules.japanese() ? japanese : english;
    }

    private static Page page(String title, String body) {
        return new Page(title, "---\ntitle: \"" + title.replace("\\", "\\\\").replace("\"", "\\\"") + "\"\n" + MARK + "\n---\n\n" + body.stripTrailing() + "\n");
    }

    // What there is to look at

    private List<Rules.Rule> told() {
        return rules.all().stream().filter(rule -> !rule.stories().isEmpty()).toList();
    }

    private List<Rules.Rule> tested() {
        return rules.all().stream().filter(rule -> rule.stories().isEmpty() && rule.isChecked()).toList();
    }

    private List<Rules.Rule> unchecked() {
        return rules.all().stream().filter(rule -> !rule.isChecked()).toList();
    }

    private List<StoryReport> unruled() {
        return reports.stream().filter(report -> report.rules().isEmpty()).toList();
    }

    private List<StoryReport> failed() {
        return reports.stream().filter(StoryReport::failed).toList();
    }

    private List<StoryReport> notRun() {
        return reports.stream().filter(report -> !report.failed() && !report.passed()).toList();
    }

    /** The transitions no story that ends well goes through. */
    private List<String> unfollowed() {
        var followed = reports.stream().filter(report -> report.passed() && report.story().code() < 400)
                .flatMap(report -> report.steps().stream()).map(StoryReport.Step::rel).collect(Collectors.toSet());

        return alps.transitions().stream().filter(id -> !followed.contains(id)).toList();
    }

    // Index

    private String index() {
        var text = new StringBuilder("# Story Docs\n\n");
        text.append("**[").append(say("Rules", "決まりの一覧")).append("](rules.md)** (").append(rules.all().size()).append(")\n\n");
        text.append("- ").append(say("With a story", "ストーリーで確かめる")).append(": ").append(told().size()).append('\n');
        text.append("- [").append(say("With a test alone", "テストだけで確かめる")).append("](rules.md#tested): ").append(tested().size()).append('\n');
        text.append("- [**").append(say("With nothing", "確かめるものが無い")).append("**](rules.md#unchecked): ").append(unchecked().size()).append("\n\n");
        text.append("**").append(say("Stories", "ストーリー")).append("** (").append(reports.size()).append(")\n\n");
        text.append("- ").append(say("Passed", "通った")).append(": ").append(reports.size() - failed().size() - notRun().size()).append('\n');
        count(text, say("Failed", "失敗した"), failed());
        count(text, say("Not run", "実行していない"), notRun());
        text.append("- ").append(say("Without a screen, checked on the API", "画面が無く、API で確かめた")).append(": ").append(reports.stream().filter(report -> report.story().apiOnly()).count()).append('\n');
        text.append("- [**").append(say("Under no rule", "決まりに結ばれていない")).append("**](rules.md#unruled): ").append(unruled().size()).append('\n');
        if (!alps.transitions().isEmpty()) {
            text.append("\n**").append(say("Transitions", "遷移")).append("** (").append(alps.transitions().size()).append(")\n\n- [**")
                    .append(say("Not followed", "たどられていない")).append("**](#unfollowed): ").append(unfollowed().size()).append('\n');
        }

        if (differences != null) {
            text.append("- [**").append(say("Not as the design says", "設計と違う")).append("**](#differences): ").append(differences.size()).append('\n');
        }

        text.append("\n| " + say("Story | Flow", "ストーリー | 通った道") + " |\n| --- | --- |\n");
        var flows = new LinkedHashMap<String, List<StoryReport>>();
        reports.forEach(report -> report.story().flow().forEach(flow -> flows.computeIfAbsent(flow, name -> new ArrayList<>()).add(report)));
        flows.forEach((flow, stories) -> {
            var wish = rules.wishes().stream().filter(it -> it.flows().contains(flow)).findFirst();
            text.append("| **").append(inline(wish.map(Rules.Wish::text).orElse(flow))).append("** | |\n");
            stories.forEach(report -> text.append(indexRow(report)));
        });
        var untagged = reports.stream().filter(report -> report.story().flow().isEmpty()).toList();
        if (!untagged.isEmpty()) {
            text.append(flows.isEmpty() ? "" : "| **" + say("Untagged", "フローの無いもの") + "** | |\n");
            untagged.forEach(report -> text.append(indexRow(report)));
        }

        text.append(everywhere());
        if (!alps.transitions().isEmpty()) {
            text.append("\n<a id=\"unfollowed\"></a>\n\n## ").append(say("Unfollowed Transitions", "たどられていない遷移")).append(" (").append(unfollowed().size()).append(")\n\n");
            unfollowed().forEach(id -> text.append("- `").append(id).append('`').append(titled(id)).append('\n'));
        }

        if (differences != null) {
            text.append("\n<a id=\"differences\"></a>\n\n## ").append(say("Not as the Design Says", "設計と違う所")).append(" (").append(differences.size()).append(")\n\n");
            differences.forEach(it -> text.append("- ").append(inline(it.text())).append("<br>")
                    .append(it.reason().isEmpty() ? say("**not settled**", "**直していない**") : say("Meant: ", "わざと: ") + inline(it.reason())).append('\n'));
        }

        return text.toString();
    }

    private String everywhere() {
        var text = new StringBuilder();
        everywhere.forEach((actor, parts) -> {
            if (!parts.isEmpty()) {
                text.append(everywhere.size() == 1 ? "" : "**" + (actor == null ? say("Nobody signed in", "ログインしていない人") : inline(actor(actor))) + "**\n\n")
                        .append(fenced(parts.stream().map(ScreenWords.Part::words).collect(Collectors.joining("\n"))));
            }
        });

        return text.isEmpty() ? "" : "\n<a id=\"everywhere\"></a>\n\n## " + say("Words on Every Page", "どの画面にもある言葉") + "\n\n"
                + say("The stories tell them only where a page has others.", "ストーリーのページには、これと違う画面のときだけ書く。") + "\n\n" + text.toString().stripTrailing() + '\n';
    }

    private String actor(Integer actor) {
        return rules.actors().getOrDefault(actor, actor.toString());
    }

    private void count(StringBuilder text, String what, List<StoryReport> which) {
        text.append("- ").append(what).append(": ").append(which.size()).append('\n');
        which.forEach(report -> text.append("    - ").append(link(report)).append('\n'));
    }

    private String indexRow(StoryReport report) {
        var paths = report.paths();
        var flow = new ArrayList<String>();
        if (paths.size() > 1) {
            flow.add(inline(paths.getFirst()));
        }

        if (paths.size() > 2) {
            flow.add(inline(paths.get(1)) + " (" + (paths.size() - 2) + ")");
        }

        flow.add(inline(paths.getLast()) + " `" + report.story().code() + "`");

        return "| " + link(report) + problem(report) + " | " + String.join("<br>", flow) + " |\n";
    }

    // Rules

    private String rulesPage() {
        var text = new StringBuilder("[Story Docs](index.md)\n\n# ").append(say("Rules", "決まり"));
        text.append("\n\n<a id=\"unchecked\"></a>\n\n**").append(say("Rules nothing checks", "確かめるものが無い決まり")).append("** (").append(unchecked().size()).append(")\n\n");
        unchecked().forEach(rule -> text.append("- ").append(link(rule, "")).append('\n'));
        text.append("\n<a id=\"tested\"></a>\n\n**").append(say("Rules checked by a test alone, which has no screen to read", "テストだけで確かめる決まり（読める画面が無い）")).append("** (").append(tested().size()).append(")\n\n");
        tested().forEach(rule -> text.append("- ").append(link(rule, "")).append('\n'));
        text.append("\n<a id=\"unruled\"></a>\n\n**").append(say("Stories under no rule", "決まりに結ばれていないストーリー")).append("** (").append(unruled().size()).append(")\n\n");
        unruled().forEach(report -> text.append("- ").append(link(report)).append('\n'));
        for (var wish : rules.wishes()) {
            text.append("\n## ").append(inline(wish.text())).append('\n');
            wish.rules().forEach(rule -> rule(text, rule));
            var rest = unruled().stream().filter(report -> report.story().flow().stream().anyMatch(wish.flows()::contains)).toList();
            if (!rest.isEmpty()) {
                text.append("\n### ").append(say("Stories under no rule", "決まりに結ばれていないストーリー")).append("\n\n");
                stories(text, rest);
            }
        }

        return text.toString();
    }

    private void rule(StringBuilder text, Rules.Rule rule) {
        text.append("\n<a id=\"").append(rule.anchor()).append("\"></a>\n\n### ").append(inline(rule.text())).append("\n\n");
        if (!rule.isChecked()) {
            text.append("> **").append(say("No story and no test checks this rule.", "この決まりを確かめるストーリーもテストも無い。")).append("**\n\n");
        }

        stories(text, reports.stream().filter(report -> rule.stories().contains(report.story().name())).toList());
        rule.tests().forEach(test -> text.append("- ").append(say("Test: ", "テスト: ")).append('`').append(test).append("`\n"));
        rule.notes().forEach(note -> text.append("- ").append(say("Note: ", "補足: ")).append(inline(note)).append('\n'));
    }

    private void stories(StringBuilder text, List<StoryReport> stories) {
        if (stories.isEmpty()) {
            return;
        }

        text.append("| ").append(say("Story", "ストーリー")).append(" | ").append(say("Where it ends", "終わり")).append(" |\n| --- | --- |\n");
        for (var report : stories) {
            text.append("| ").append(link(report)).append(problem(report))
                    .append(report.story().description() == null ? "" : "<br>" + inline(report.story().description())).append(" | ").append(end(report)).append(" |\n");
        }

        text.append('\n');
    }

    /** The last screen, or what the row checks where no screen shows it. */
    private String end(StoryReport report) {
        if (forBrowser && !report.screens().isEmpty() && report.screens().getLast().number() == report.steps().size()) {
            return "<a href=\"" + report.slug() + ".md\">" + picture(report, report.screens().getLast(), 420) + "</a>";
        }

        var message = report.checks().get("message");
        if (report.checks().isEmpty() && !report.story().screen().isEmpty()) {
            return "`" + report.story().code() + "` " + report.story().screen().stream().map(StoryPages::inline).collect(Collectors.joining("<br>"));
        }

        return "`" + report.story().code() + "` " + (message == null
                ? report.checks().entrySet().stream().map(check -> inline(check.getKey()) + ": " + inline(check.getValue())).collect(Collectors.joining("<br>"))
                : inline(message));
    }

    // A story

    private String storyPage(StoryReport report) {
        var story = report.story();
        var text = new StringBuilder("[Story Docs](index.md) · [").append(say("Rules", "決まり")).append("](rules.md)\n\n# ").append(inline(story.name())).append("\n\n");
        if (story.description() != null) {
            text.append(inline(story.description())).append("\n\n");
        }

        if (report.failed()) {
            text.append("> **").append(say("This story failed.", "このストーリーは失敗した。")).append("**\n\n").append(fenced(report.failures()));
        } else if (!report.passed()) {
            text.append("> **").append(say("No test ran this story.", "このストーリーは実行されていない。")).append("**\n\n");
        }

        text.append("**").append(say("Rules it checks", "確かめる決まり")).append("**\n\n");
        report.rules().forEach(rule -> text.append("- ").append(link(rule, "rules.md")).append('\n'));
        if (report.rules().isEmpty()) {
            text.append(say("None.", "無い。")).append('\n');
        }

        if (!story.notes().isEmpty()) {
            text.append("\n**").append(say("Notes", "補足")).append("**\n\n");
            story.notes().forEach((name, value) -> text.append("- **").append(name).append("**: ").append(value).append('\n'));
        }

        text.append('\n').append(steps(report)).append(checked(report)).append(screens(report));
        text.append("**").append(say("Story URI", "ストーリーの URI")).append("**\n\n").append(fenced(story.uri()));
        if (forBrowser || report.screens().isEmpty()) {
            details(text, say("HTTP Log (API)", "HTTP のやり取り（API）"), report.httpLog());
        }

        if (forBrowser) {
            details(text, say("HTTP Log (HTML)", "HTTP のやり取り（画面）"), report.htmlLog());
            details(text, say("Semantic Log", "通った道の木"), report.tree());
        }

        return text.toString();
    }

    private String steps(StoryReport report) {
        var start = AppUri.parse(report.story().uri());
        var name = starts.get(start(report));
        var text = new StringBuilder("**").append(say("Steps", "たどった道")).append("**\n\n");
        if (report.story().actor() != null) {
            text.append(say("Signed in as: ", "ログインしている人: ")).append(inline(actor(report.story().actor()))).append("\n\n");
        }

        text.append("1. ").append(say("Open", "開く")).append(": ").append(name == null ? "" : "**" + inline(name) + "** ").append('`').append(start.path()).append('`').append(inputs(StoryReport.texts(start.query()))).append('\n');
        for (var step : report.steps()) {
            var button = buttons.get(step.rel());
            text.append("1. ").append(step.label().isEmpty() ? "" : "**" + inline(step.label()) + "** ").append('`').append(step.rel()).append('`')
                    .append(!step.label().isEmpty() ? "" : button == null ? titled(step.rel()) : " " + inline(button)).append(inputs(step.inputs())).append('\n');
        }

        return text.append('\n').toString();
    }

    private String inputs(Map<String, String> inputs) {
        return inputs.entrySet().stream()
                .map(input -> "\n    - " + inline(input.getKey()) + ": " + (input.getValue().isEmpty() ? say("(empty)", "（空）") : inline(input.getValue())))
                .collect(Collectors.joining());
    }

    private String checked(StoryReport report) {
        var text = new StringBuilder("**").append(say("Checked at the end", "終わりに確かめたこと")).append("**: ").append(inline(report.story().path())).append(" `").append(report.story().code()).append("`\n\n");
        if (!report.checks().isEmpty()) {
            var screen = report.screens().isEmpty() || report.screens().getLast().number() != report.steps().size() ? null : report.screens().getLast();
            text.append("| ").append(say("Item | Value", "項目 | 値")).append(screen == null ? "" : say(" | On the screen", " | 画面では"))
                    .append(screen == null ? " |\n| --- | --- |\n" : " |\n| --- | --- | --- |\n");
            report.checks().forEach((name, value) -> text.append("| ").append(inline(name)).append(" | ").append(inline(value))
                    .append(screen == null ? "" : " | " + inline(screen.shown(name))).append(" |\n"));
            text.append('\n');
            if (report.passed() && !report.isCompared()) {
                text.append("> ").append(say("The values were not compared: this run followed the story on the pages alone.", "値は比べていない。この実行では、画面だけでたどった。")).append("\n\n");
            }
        }

        if (!report.story().screen().isEmpty()) {
            text.append(say("On the screen:", "画面にある言葉:")).append("\n\n");
            report.story().screen().forEach(words -> text.append("- ").append(inline(words)).append('\n'));
            text.append('\n');
        }

        return text.toString();
    }

    private String screens(StoryReport report) {
        if (report.screens().isEmpty()) {
            return report.story().apiOnly()
                    ? "> " + say("No screen: the row is `apiOnly`, one that follows a link the pages do not offer. It was checked on the API, whose log is below.", "画面が無い理由: 画面が出さないリンクをたどるストーリー（`stories.json` の `apiOnly`）なので、API で確かめた。やり取りは下にある。") + "\n\n" : "";
        }

        var text = new StringBuilder("<details open><summary>").append(say("Screen Log", "画面")).append(" (").append(report.screens().size()).append(")</summary>\n\n");
        var known = everywhere.getOrDefault(report.story().actor(), List.of());
        if (!known.isEmpty()) {
            text.append(say("[Words on every page](index.md#everywhere) are left out.", "[どの画面にもある言葉](index.md#everywhere)は省いた。")).append("\n\n");
        }

        for (var screen : report.screens()) {
            if (screen.number() > 0) {
                var step = report.steps().get(screen.number() - 1);
                text.append("<p align=\"center\">↓ ").append(step.label().isEmpty() ? "" : "<b>" + Html.escape(step.label()) + "</b> ").append("<code>").append(step.rel()).append("</code></p>\n\n");
            }

            text.append("<p align=\"center\">").append(caption(screen)).append("</p>\n\n");
            if (forBrowser) {
                text.append("<p><a href=\"").append(source(report, screen)).append("\">").append(picture(report, screen, 1280)).append("</a></p>\n\n");
            }

            var tags = screen.around().stream().map(ScreenWords.Part::tag).toList();
            known.stream().filter(part -> !tags.contains(part.tag())).forEach(part -> text.append("> ")
                    .append(say("Not here, though on every page: ", "どの画面にもあるのに、ここには無い言葉: ")).append(inline(part.words().replace("\n", " / "))).append("\n\n"));

            text.append(forBrowser ? "<details><summary>" : "<details open><summary>").append(say("The words on the screen", "画面の言葉")).append("</summary>\n\n")
                    .append(fenced(screen.words(known))).append("</details>\n\n");
        }

        return text.append("</details>\n\n").toString();
    }

    private String caption(StoryReport.Screen screen) {
        var state = screen.state();
        return "<b>" + Html.escape(screen.heading()) + "</b> <code>" + (state == null ? Html.escape(screen.path()) : state) + "</code>" + (screen.code() == 200 ? "" : " <code>" + screen.code() + "</code>");
    }

    // Parts

    private static String link(StoryReport report) {
        return "[" + inline(report.story().name()) + "](" + report.slug() + ".md)";
    }

    private String link(Rules.Rule rule, String page) {
        // Two wishes can have a rule of the same text, and only the wish tells which one this is
        var same = rules.all().stream().filter(other -> other.text().equals(rule.text())).count() > 1;
        var wish = rules.wishes().stream().filter(it -> it.rules().contains(rule)).findFirst();

        return "[" + inline(rule.text()) + "](" + page + "#" + rule.anchor() + ")" + (same && wish.isPresent() ? " — " + inline(wish.get().text()) : "");
    }

    private String titled(String id) {
        var title = alps.title(id);

        return title == null ? "" : " " + inline(title);
    }

    private String problem(StoryReport report) {
        return report.failed() ? say(" **failed**", " **失敗**") : report.passed() ? "" : say(" **not run**", " **実行していない**");
    }

    private static String picture(StoryReport report, StoryReport.Screen screen, int width) {
        var state = screen.state();

        return "<img src=\"" + source(report, screen) + "\" width=\"" + width + "\" alt=\"" + Html.escape(state == null ? screen.path() : state) + "\" loading=\"lazy\">";
    }

    private static String source(StoryReport report, StoryReport.Screen screen) {
        return SCREENS + "/" + report.slug() + "/" + screen.file();
    }

    private static void details(StringBuilder text, String name, String content) {
        if (!content.isBlank()) {
            text.append("<details><summary>").append(name).append("</summary>\n\n").append(fenced(content)).append("</details>\n\n");
        }
    }

    private static String fenced(String content) {
        var fence = "```";
        while (content.contains(fence)) {
            fence += "`";
        }

        return fence + "text\n" + content.stripTrailing() + "\n" + fence + "\n\n";
    }

    /** Text as it is, on one line and without the marks of Markdown. */
    private static String inline(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replaceAll("([\\\\`*_\\[\\]|~])", "\\\\$1").replaceAll("\\R", "<br>");
    }
}
