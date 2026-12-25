package bear.resource.story;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * The rules of {@code stories.md} and what checks each of them.
 *
 * <pre>
 * - As a user, I want to split my todos into lists, so that they do not get mixed.
 *   - Flow: flow-user-split-lists
 *   - Rule: Two lists cannot have the same name.
 *     - Story: User cannot create two lists with the same name
 *     - Test: todo.ApiStoryTest#aBodyTheSchemaDoesNotAllowIsRefused
 *     - Note: what is not checked
 * </pre>
 *
 * <p>The words may be Japanese: フロー, 決まり, ストーリー, テスト, 補足. {@code - Actor 1: Hanako, an applicant} (操作する人) tells who
 * the {@code actor} of a row is.
 */
record Rules(boolean japanese, List<Wish> wishes, Map<Integer, String> actors) {
    private static final Pattern ACTOR = Pattern.compile("- (?:Actor|操作する人) *(\\d+): *(.+)");
    private static final Pattern WISH = Pattern.compile("- (As .+|.+として、.+)");
    private static final Pattern FLOW = Pattern.compile(" {2}- (?:Flow|フロー): *(\\S+)");
    private static final Pattern RULE = Pattern.compile(" {2}- (Rule|決まり): *(.+)");
    private static final Pattern CHECK = Pattern.compile(" {4}- (?:(Story|ストーリー)|(Test|テスト)|Note|補足): *(.+)");

    /** What someone wants. */
    record Wish(String text, List<String> flows, List<Rule> rules) {
    }

    /**
     * @param anchor made of the text: a number would change with every rule that is put above this one
     * @param stories the names of the rows of {@code stories.json}
     */
    record Rule(String anchor, String text, List<String> stories, List<String> tests, List<String> notes) {
        boolean isChecked() {
            return !stories.isEmpty() || !tests.isEmpty();
        }
    }

    List<Rule> all() {
        return wishes.stream().flatMap(wish -> wish.rules().stream()).toList();
    }

    List<Rule> of(Story story) {
        return all().stream().filter(rule -> rule.stories().contains(story.name())).toList();
    }

    static Rules parse(String markdown) {
        var wishes = new ArrayList<Wish>();
        var actors = new HashMap<Integer, String>();
        var seen = new HashMap<String, Integer>();
        var japanese = false;
        @Nullable Rule rule = null;
        for (var line : markdown.split("\\R")) {
            var actor = ACTOR.matcher(line);
            if (actor.matches()) {
                actors.put(Integer.valueOf(actor.group(1)), actor.group(2).strip());
            }

            var wish = WISH.matcher(line);
            if (wish.matches()) {
                wishes.add(new Wish(wish.group(1).strip(), new ArrayList<>(), new ArrayList<>()));
                rule = null;
                continue;
            }

            if (line.matches("\\S.*")) {
                rule = null;
            }

            var flow = FLOW.matcher(line);
            var text = RULE.matcher(line);
            var check = CHECK.matcher(line);
            if (flow.matches() && !wishes.isEmpty()) {
                wishes.getLast().flows().add(flow.group(1));
            } else if (text.matches() && !wishes.isEmpty()) {
                var rules = wishes.getLast().rules();
                var anchor = Story.slug(text.group(2));
                var same = seen.merge(anchor, 1, Integer::sum);
                rule = new Rule(same == 1 ? anchor : anchor + '-' + same, text.group(2).strip(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
                rules.add(rule);
                japanese |= text.group(1).equals("決まり");
            } else if (check.matches() && rule != null) {
                (check.group(1) != null ? rule.stories() : check.group(2) != null ? rule.tests() : rule.notes()).add(check.group(3).strip());
            }
        }

        return new Rules(japanese, wishes, actors);
    }

    /** The checks that name nothing: a story that is no row, or a test that is not there. A rule they stand under would look checked. */
    List<String> broken(List<Story> stories) {
        var names = stories.stream().map(Story::name).toList();
        var broken = new ArrayList<String>();
        for (var rule : all()) {
            rule.stories().stream().filter(name -> !names.contains(name)).forEach(name -> broken.add(rule.text() + " Story: " + name));
            rule.tests().stream().filter(test -> !exists(test)).forEach(test -> broken.add(rule.text() + " Test: " + test));
        }

        return broken;
    }

    private static boolean exists(String test) {
        var parts = test.split("#", 2);
        try {
            var type = Class.forName(parts[0], false, Rules.class.getClassLoader());

            return parts.length == 2 && List.of(type.getDeclaredMethods()).stream().anyMatch(method -> method.getName().equals(parts[1]));
        } catch (ClassNotFoundException e) {
            return false;
        }
    }
}
