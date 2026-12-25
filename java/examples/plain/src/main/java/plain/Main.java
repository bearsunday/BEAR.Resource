package plain;

import bear.resource.Method;
import bear.resource.ResourceClient;
import bear.resource.ResourceException;
import bear.resource.Response;
import java.util.Map;

/** A small library with no framework: the resources are objects, and the client finds them by URI. */
public final class Main {
    private Main() {
    }

    /** A link that leads nowhere is told here, before the first request. */
    static ResourceClient client() {
        var library = new Library();

        return ResourceClient.of(new Books(library), new Book(library), new Author(library));
    }

    public static void main(String[] args) {
        var client = client();

        var book = client.get("app://self/book?id=1");
        print(book);
        System.out.println("    著者: " + book.embedded().get("author").content());

        print(client.get("app://self/book?id=1#link=self:author"));
        print(client.get("app://self/books#link=crawl:catalog"));
        print(client.request(Method.POST, "app://self/books", Map.of("title", "三四郎", "authorId", 1)));
        print(client.request(Method.PUT, "app://self/book?id=1&due=2026-01-31"));
        print(client.request(Method.PUT, "app://self/book?id=1&due=2026-02-28"));

        try {
            client.request(Method.PUT, "app://self/book?id=one");
        } catch (ResourceException e) {
            System.out.println(e.code() + " " + e.errors());
        }
    }

    private static void print(Response response) {
        System.out.println(response.code() + " " + response.method() + " " + response.uri() + "\n    " + response.content());
    }
}
