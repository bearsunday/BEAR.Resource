package plain;

import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.util.Map;

@ResourceUri("app://self/author")
final class Author {
    private final Library library;

    Author(Library library) {
        this.library = library;
    }

    Resource<Library.Author> onGet(int id) {
        return library.author(id).map(Resource::ok)
                .orElseGet(() -> Resource.notFound(Map.of("message", "著者 " + id + " はいません")));
    }
}
