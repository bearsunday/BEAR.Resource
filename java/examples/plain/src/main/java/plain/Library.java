package plain;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** What the resources read and change. A real application has a database here. */
final class Library {
    record Author(int id, String name) {
    }

    /** @param due when a book on loan comes back; null for a book on the shelf */
    record Book(int id, String title, int authorId, @Nullable LocalDate due) {
    }

    private final Map<Integer, Author> authors = Map.of(1, new Author(1, "夏目漱石"), 2, new Author(2, "森鷗外"));
    private final Map<Integer, Book> books = new LinkedHashMap<>();

    Library() {
        add("こころ", 1);
        add("舞姫", 2);
    }

    List<Book> books() {
        return List.copyOf(books.values());
    }

    Optional<Book> book(int id) {
        return Optional.ofNullable(books.get(id));
    }

    Optional<Author> author(int id) {
        return Optional.ofNullable(authors.get(id));
    }

    Book add(String title, int authorId) {
        var book = new Book(books.size() + 1, title, authorId, null);
        books.put(book.id(), book);

        return book;
    }

    void lend(Book book, LocalDate due) {
        books.put(book.id(), new Book(book.id(), book.title(), book.authorId(), due));
    }
}
