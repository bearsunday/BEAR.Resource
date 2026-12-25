package bear.resource;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/** Puts together the tree of one {@code crawl:name}. A URI that appears twice in it is requested once. */
final class Crawler {
    private final String name;
    private final ResourceRegistry registry;
    private final BodyTree trees;
    private final Function<AppUri, Response> get;
    private final Map<String, @Nullable Object> visited = new HashMap<>();

    Crawler(String name, ResourceRegistry registry, BodyTree trees, Function<AppUri, Response> get) {
        this.name = name;
        this.registry = registry;
        this.trees = trees;
        this.get = get;
    }

    /** The body of the response with the resources its links lead to in each row, and so on from there. */
    @Nullable Object tree(Response response) {
        var links = registry.get(response.uri().base()).links(response.method()).stream()
                .filter(link -> link.crawl().equals(name)).toList();
        var body = trees.of(response.content());
        if (links.isEmpty()) {
            return body;
        }

        return body instanceof List<?> rows ? rows.stream().map(row -> grow(row, links)).toList() : grow(body, links);
    }

    private @Nullable Object grow(@Nullable Object row, List<Link> links) {
        if (!(row instanceof Map<?, ?>)) {
            throw new LinkException("crawl:" + name + " needs rows of names and values, not " + row);
        }

        var values = BodyValues.of(row);
        var grown = new LinkedHashMap<Object, @Nullable Object>((Map<?, ?>) row);
        for (var link : links) {
            grown.put(link.rel(), visit(LinkTemplate.parse(link.href()).expand(values)));
        }

        return grown;
    }

    private @Nullable Object visit(AppUri uri) {
        var key = uri.toString();
        if (visited.containsKey(key)) {
            return visited.get(key);
        }

        // Its place is taken before it grows, so a tree that leads back to itself ends
        var response = get.apply(uri);
        visited.put(key, trees.of(response.content()));
        var tree = response.resource().isError() ? response.content() : tree(response);
        visited.put(key, tree);

        return tree;
    }
}
