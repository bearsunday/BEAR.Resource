package bear.resource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/**
 * Puts together the tree of one {@code crawl:name}. A URI that appears twice in it is requested once.
 *
 * <p>It first reads what the tree needs, level by level, so that a {@link DataLoader} gets the rows of a whole level at
 * once, however many resources they came from. Then it joins what it has read.
 */
final class Crawler {
    private final String name;
    private final ResourceRegistry registry;
    private final BodyTree trees;
    private final ParameterConverter converter;
    private final Function<AppUri, Response> get;
    private final Map<Source, Node> nodes = new HashMap<>();
    private final Map<Source, @Nullable Object> grown = new HashMap<>();

    /** Where a body is read: from the resource, when the loader is {@code DataLoader} itself, or from a loader. */
    private record Source(Class<?> loader, AppUri uri) {
    }

    private record Branch(String rel, Class<?> loader, LinkTemplate template) {
        Source source(Map<String, Object> values) {
            return new Source(loader, template.expand(values));
        }
    }

    /** A body before anything is added to it, and the links to follow from each of its rows. */
    private record Node(@Nullable Object body, List<Branch> branches) {
        List<?> rows() {
            return body instanceof List<?> rows ? rows : Collections.singletonList(body);
        }
    }

    Crawler(String name, ResourceRegistry registry, BodyTree trees, ParameterConverter converter, Function<AppUri, Response> get) {
        this.name = name;
        this.registry = registry;
        this.trees = trees;
        this.converter = converter;
        this.get = get;
    }

    /** The body of the response with the resources its links lead to in each row, and so on from there. */
    @Nullable Object tree(Response response) {
        var root = new Node(trees.of(response.content()), branches(response.uri(), response.method()));
        var level = List.of(root);
        while (!level.isEmpty()) {
            level = read(unread(level));
        }

        return grow(root);
    }

    private List<Branch> branches(AppUri uri, Method method) {
        return registry.get(uri.base()).links(method).stream()
                .filter(link -> link.crawl().equals(name))
                .map(link -> new Branch(link.rel(), link.loader(), LinkTemplate.parse(link.href())))
                .toList();
    }

    private Set<Source> unread(List<Node> level) {
        var sources = new LinkedHashSet<Source>();
        for (var node : level) {
            if (node.branches().isEmpty()) {
                continue;
            }

            for (var row : node.rows()) {
                if (!(row instanceof Map<?, ?>)) {
                    throw new LinkException("crawl:" + name + " needs rows of names and values, not " + row);
                }

                var values = BodyValues.of(row);
                node.branches().stream().map(branch -> branch.source(values)).filter(source -> !nodes.containsKey(source)).forEach(sources::add);
            }
        }

        return sources;
    }

    private List<Node> read(Set<Source> sources) {
        var level = new ArrayList<Node>();
        var batches = new LinkedHashMap<Class<?>, List<AppUri>>();
        for (var source : sources) {
            if (source.loader() != DataLoader.class) {
                batches.computeIfAbsent(source.loader(), loader -> new ArrayList<>()).add(source.uri());

                continue;
            }

            var response = get.apply(source.uri());
            var node = response.resource().isError()
                    ? new Node(response.content(), List.of())
                    : new Node(trees.of(response.content()), branches(source.uri(), Method.GET));
            nodes.put(source, node);
            level.add(node);
        }

        batches.forEach((loader, uris) -> registry.loader(loader).load(uris, converter).forEach((uri, body) -> {
            var node = new Node(trees.of(body), body == null ? List.of() : branches(uri, Method.GET));
            nodes.put(new Source(loader, uri), node);
            level.add(node);
        }));

        return level;
    }

    private @Nullable Object grow(Node node) {
        if (node.branches().isEmpty()) {
            return node.body();
        }

        var rows = node.rows().stream().map(row -> grow((Map<?, ?>) row, node.branches())).toList();

        return node.body() instanceof List<?> ? rows : rows.getFirst();
    }

    private Object grow(Map<?, ?> row, List<Branch> branches) {
        var values = BodyValues.of(row);
        var tree = new LinkedHashMap<Object, @Nullable Object>(row);
        for (var branch : branches) {
            tree.put(branch.rel(), grow(branch.source(values)));
        }

        return tree;
    }

    private @Nullable Object grow(Source source) {
        if (!grown.containsKey(source)) {
            // Its place is taken before it grows, so a tree that leads back to itself ends
            var node = Objects.requireNonNull(nodes.get(source));
            grown.put(source, node.body());
            grown.put(source, grow(node));
        }

        return grown.get(source);
    }
}
