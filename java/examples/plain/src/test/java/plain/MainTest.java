package plain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import bear.resource.InputError;
import bear.resource.LinkException;
import bear.resource.Method;
import bear.resource.ResourceClient;
import bear.resource.ResourceException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MainTest {
    private static final Library.Author SOSEKI = new Library.Author(1, "夏目漱石");

    private final ResourceClient client = Main.client();

    @Test
    void theAuthorStandsBesideTheBook() {
        var book = client.get("app://self/book?id=1");

        assertEquals(new Library.Book(1, "こころ", 1, null), book.content());
        assertEquals(SOSEKI, book.embedded().get("author").content());
    }

    @Test
    void aLinkIsFollowed() {
        assertEquals(SOSEKI, client.get("app://self/book?id=1#link=self:author").content());
    }

    @Test
    void aCrawlAddsTheAuthorToEachBook() {
        var books = (List<?>) client.get("app://self/books#link=crawl:catalog").content();

        assertEquals(
                List.of(Map.of("id", 1, "name", "夏目漱石"), Map.of("id", 2, "name", "森鷗外")),
                books.stream().map(book -> ((Map<?, ?>) book).get("author")).toList());
    }

    @Test
    void aBookIsAdded() {
        var created = client.request(Method.POST, "app://self/books", Map.of("title", "三四郎", "authorId", 1));

        assertEquals(201, created.code());
        assertEquals("/book?id=3", created.resource().location());
        assertEquals(new Library.Book(3, "三四郎", 1, null), client.get("app://self/book?id=3").content());
    }

    @Test
    void aBookOnLoanIsNotLentAgain() {
        assertEquals(303, client.request(Method.PUT, "app://self/book?id=1&due=2026-01-31").code());

        var refused = client.request(Method.PUT, "app://self/book?id=1&due=2026-02-28");
        assertEquals(409, refused.code());
        assertEquals(Map.of("message", "こころ は貸出中です"), refused.content());
        assertEquals(LocalDate.of(2026, 1, 31), ((Library.Book) client.get("app://self/book?id=1").content()).due());
    }

    @Test
    void whatIsMissingAndWhatDoesNotFitAreToldAtOnce() {
        var refused = assertThrows(ResourceException.class, () -> client.request(Method.PUT, "app://self/book?id=one"));

        assertEquals(400, refused.code());
        assertEquals(List.of("id", "due"), refused.errors().stream().map(InputError::field).toList());
    }

    @Test
    void aLinkThatLeadsNowhereIsFoundAtTheStart() {
        var broken = assertThrows(LinkException.class, () -> ResourceClient.of(new Book(new Library())));

        assertTrue(broken.getMessage().contains("app://self/author?id={authorId}: no such resource"));
    }

    @Test
    void theProgramRuns() {
        Main.main(new String[0]);
    }
}
