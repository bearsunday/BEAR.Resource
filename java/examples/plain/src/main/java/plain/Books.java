package plain;

import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.util.List;
import java.util.Map;

@ResourceUri("app://self/books")
final class Books {
    private final Library library;

    Books(Library library) {
        this.library = library;
    }

    @Link(rel = "book", href = "app://self/book{?id}")
    @Link(rel = "author", href = "app://self/author?id={authorId}", crawl = "catalog")
    Resource<List<Library.Book>> onGet() {
        return Resource.ok(library.books());
    }

    Resource<Library.Book> onPost(String title, int authorId) {
        if (library.author(authorId).isEmpty()) {
            return Resource.refused(422, Map.of("message", "著者 " + authorId + " はいません"));
        }

        var book = library.add(title, authorId);

        return Resource.created("/book?id=" + book.id(), book);
    }
}
