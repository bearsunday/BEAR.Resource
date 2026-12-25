package plain;

import bear.resource.Embed;
import bear.resource.Link;
import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.time.LocalDate;
import java.util.Map;

@ResourceUri("app://self/book")
final class Book {
    private final Library library;

    Book(Library library) {
        this.library = library;
    }

    @Embed(rel = "author", src = "app://self/author?id={authorId}")
    @Link(rel = "author", href = "app://self/author?id={authorId}")
    @Link(rel = "lend", href = "app://self/book{?id,due}", method = Method.PUT)
    Resource<Library.Book> onGet(int id) {
        return library.book(id).map(Resource::ok).orElseGet(() -> notFound(id));
    }

    Resource<Library.Book> onPut(int id, LocalDate due) {
        var book = library.book(id);
        if (book.isEmpty()) {
            return notFound(id);
        }

        if (book.get().due() != null) {
            return Resource.conflict(Map.of("message", book.get().title() + " は貸出中です"));
        }

        library.lend(book.get(), due);

        return Resource.seeOther("/book?id=" + id);
    }

    private static Resource<Library.Book> notFound(int id) {
        return Resource.notFound(Map.of("message", "本 " + id + " はありません"));
    }
}
