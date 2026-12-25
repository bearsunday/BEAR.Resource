package bear.resource.story;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class ScreenWordsTest {
    private static final String URI = "http://localhost:8080/inbox?sort=amount&page=1";

    @Test
    void aLinkTellsWhereItLeads() {
        assertThat(told("<h1>Inbox</h1><p>1 / 2 <a href=\"/inbox?sort=amount&amp;page=2\">Next</a></p>")).isEqualTo("Inbox\n1 / 2 Next (/inbox?sort=amount&page=2)");
        assertThat(told("<a href=\"?page=2\">Next</a>")).isEqualTo("Next (/inbox?page=2)");
        assertThat(told("<a href=\"https://example.com/help\">Help</a>")).isEqualTo("Help (https://example.com/help)");
        assertThat(told("<a href=\"/a?word=%E7%A8%9F%E8%AD%B0%26+%20x\">A</a>")).isEqualTo("A (/a?word=稟議%26+%20x)");
        assertThat(ScreenWords.of("<a href=\"/inbox?page=2\">Next</a>")).isEqualTo("Next");
    }

    /** Each row would say the same address with another id. */
    @Test
    void aRowOfAListDoesNotTellAndAPagerMadeOfAListDoes() {
        assertThat(told("<ul><li><a href=\"/request?id=1\">A desk</a></li></ul><table><tr><td><a href=\"/request?id=1\">A chair</a></td></tr></table>")).isEqualTo("A desk\nA chair");
        assertThat(told("<nav><ul><li><a href=\"?page=2\">Next</a></li></ul></nav>")).isEqualTo("Next (/inbox?page=2)");
    }

    @Test
    void whatLeadsToNoOtherPageOrIsAnotherInEveryRunIsNotTold() {
        assertThat(told("<a href=\"#top\">Top</a> <a href=\"tel:090\">Call</a> <a href=\"mailto:a@example.com\">Mail</a> <a>None</a>")).isEqualTo("Top Call Mail None");
        assertThat(told("<a href=\"http://localhost:54321/a;jsessionid=8F2C?_csrf=4f1&amp;resetToken=9a&amp;keyword=x\">A</a>")).isEqualTo("A (/a?_csrf=***&resetToken=***&keyword=x)");
        assertThat(told("<a href=\"/request?id=6663f520-dcfd-46dd-9164-681696f95a09\">A</a> <a href=\"/r/6663F520-DCFD-46DD-9164-681696F95A09/edit\">B</a>")).isEqualTo("A (/request?id=…) B (/r/…/edit)");
        assertThat(told("<a href=\"/slots?from=2026-01-16&amp;at=2026-01-16T04:24:49.263992Z&amp;until=2026-01-16T04%3A24&amp;page=2\">A</a>")).isEqualTo("A (/slots?from=2026-01-16&at=…&until=…&page=2)");
    }

    @Test
    void thePartsAroundAPageAreLeftOutWhereTheyAreTheKnownOnes() {
        var page = "<header><a href=\"/\">Home</a></header><nav>Menu</nav><main><header>Inbox</header><nav>1 / 2</nav></main><footer>%s</footer>";
        var known = ScreenWords.around(page.formatted("Shop"), URI);

        assertThat(known).extracting(ScreenWords.Part::words).containsExactly("Home (/)", "Menu", "Shop");
        assertThat(ScreenWords.told(page.formatted("Shop"), URI, known)).isEqualTo("Inbox\n1 / 2");
        assertThat(ScreenWords.told(page.formatted("Closed"), URI, known)).isEqualTo("Inbox\n1 / 2\nClosed");
    }

    private static String told(String html) {
        return ScreenWords.told(html, URI, List.of());
    }
}
