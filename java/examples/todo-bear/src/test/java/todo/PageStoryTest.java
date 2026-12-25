package todo;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.story.Story;
import java.util.List;
import java.util.Map;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.context.ActiveProfiles;

/** The same stories through the anchors and forms of the pages. */
@ActiveProfiles("fake")
class PageStoryTest extends AbstractHttpStoryTest {
    private static final String BAD_INPUT = "That could not be done. Check what you entered";
    private static final String NOT_FOUND = "That page does not exist.";

    static List<Story> stories() {
        return Story.load("/kata/stories.json").stream().filter(story -> !story.apiOnly()).toList();
    }

    @Override
    String accept() {
        return "text/html";
    }

    @ParameterizedTest
    @MethodSource("stories")
    void story(Story story) {
        follow(story);
    }

    @ParameterizedTest
    @CsvSource({
        "POST, /lists, listName, '', 400, " + BAD_INPUT,
        "POST, /lists, listName, '   ', 400, " + BAD_INPUT,
        "POST, /lists, other, x, 400, " + BAD_INPUT,
        "GET, /todos, listId, abc, 400, " + BAD_INPUT,
        "GET, /todos, listId, 99, 404, List not found",
        "GET, /no-such-page, id, 1, 404, " + NOT_FOUND,
    })
    void aRefusalShowsASentenceAndTheWayBack(String method, String path, String name, String value, int code, String sentence) {
        var page = user().send(method, path, Map.of(name, value));

        assertThat(page.code()).isEqualTo(code);
        assertThat(page.view()).contains(sentence).contains("href=\"/lists\"").doesNotContain("Exception");
    }

    @Test
    void theFormOfATodoHoldsItsValues() {
        var page = Jsoup.parse(user().follow("app://self/todos?listId=1#link=self:goTodo?todoId=d447aebc-2c14-4666-9879-41d2f4d6914a").view());

        assertThat(page.select("h1").text()).isEqualTo("Send the estimate");
        assertThat(page.select("input[name=title]").val()).isEqualTo("Send the estimate");
        assertThat(page.select("[name=note]").val()).isEqualTo("Do it in the morning");
    }
}
