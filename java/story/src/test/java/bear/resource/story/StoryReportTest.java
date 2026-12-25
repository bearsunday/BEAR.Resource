package bear.resource.story;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class StoryReportTest {
    private static String page(String path, String html) {
        return "curl -s -i 'http://localhost:8080" + path + "'\n\nHTTP/1.1 200\ncontent-type: text/html\n\n" + html + "\n\n";
    }

    /** What a new link leads to is looked at, and the next link is one of the page before. */
    @Test
    void theLinkAfterANewOneIsOfThePageThatHasBoth() {
        var story = new Story("s", "page://self/todos#link=new:goHelp,self:goTodo", 200, "/todo", Map.of(), null, null, null, null, null, false, null);
        var html = page("/todos", "<a class=\"goHelp\" href=\"/help\">Help</a><a class=\"goTodo\" href=\"/todo\">Buy milk</a>")
                + page("/help", "<a class=\"goTodo\" href=\"/todo\">An example</a>") + page("/todo", "<p>Buy milk</p>");

        assertThat(StoryReport.of(story, List.of(), null, false, "", "", html, Map.of()).steps()).extracting(StoryReport.Step::label)
                .containsExactly("Help", "Buy milk");
    }
}
