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
 *
 * <p>What is not there (404, 410) is null or an empty list in the tree, as with a {@link DataLoader}. Any other refusal
 * is the answer in place of the tree: a tree that leaves it out would say there is nothing.
 */
final class Crawler {
    private final String name;
    private final ResourceRegistry registry;
    private final BodyTree trees;
    private final ParameterConverter converter;
    private final ResourceObserver observer;
    private final Function<AppUri, Response> get;
    private final Map<Source, Node> nodes = new HashMap<>();
    private final Map<Source, @Nullable Object> grown = new HashMap<>();
    private @Nullable Response refused;

    /** Where a body is read: from the resource, when the loader is {@code DataLoader} itself, or from a loader. */
    private record Source(Class<?> loader, AppUri uri) {
    }

    private record Branch(String rel, Class<?> loader, LinkTemplate template) {
        Source source(Map<String, Object> values) {
            return new Source(loader, template.expand(values));
        }
    }

    /**
     * A body before anything is added to it, and the links to follow from each of its rows.
     *
     * @param origin the body as the resource gave it, whose names fill the links, as they do outside of a tree
     */
    private record Node(@Nullable Object body, @Nullable Object origin, List<Branch> branches) {
        List<?> rows() {
            return rows(body);
        }

        Map<String, Object> values(int row) {
            return BodyValues.of(rows(origin).get(row));
        }

        private static List<?> rows(@Nullable Object body) {
            return body instanceof List<?> rows ? rows : Collections.singletonList(body);
        }
    }

    Crawler(String name, ResourceRegistry registry, ResourceClient.Options options, Function<AppUri, Response> get) {
        this.name = name;
        this.registry = registry;
        this.trees = options.trees();
        this.converter = options.converter();
        this.observer = options.observer();
        this.get = get;
    }

    /** The response with the resources its links lead to in each row of its body, and so on from there. */
    Response tree(Response response) {
        var root = new Node(trees.of(response.content()), response.origin(), branches(response.uri(), response.method()));
        var level = List.of(root);
        while (!level.isEmpty()) {
            level = read(unread(level));
        }

        if (refused != null) {
            return refused;
        }

        var tree = grow(root);

        return tree == null ? response : response.withBody(tree);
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

            var rows = node.rows();
            for (var i = 0; i < rows.size(); i++) {
                if (!(rows.get(i) instanceof Map<?, ?>)) {
                    throw new LinkException("crawl:" + name + " needs rows of names and values, not " + rows.get(i));
                }

                var values = node.values(i);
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
            if (response.resource().isError() && !response.isAbsent()) {
                refused = response;

                return List.of();
            }

            var node = response.isAbsent()
                    ? new Node(registry.get(source.uri().base()).none(), null, List.of())
                    : new Node(trees.of(response.content()), response.origin(), branches(source.uri(), Method.GET));
            nodes.put(source, node);
            level.add(node);
        }

        batches.forEach((loader, uris) -> {
            observer.loaderRequest(List.copyOf(uris));
            registry.loader(loader).load(uris, converter).forEach((uri, body) -> {
                var node = new Node(trees.of(body), body, body == null ? List.of() : branches(uri, Method.GET));
                nodes.put(new Source(loader, uri), node);
                level.add(node);
            });
        });

        return level;
    }

    private @Nullable Object grow(Node node) {
        if (node.branches().isEmpty()) {
            return node.body();
        }

        var rows = new ArrayList<Object>();
        for (var row : node.rows()) {
            rows.add(grow((Map<?, ?>) row, node.values(rows.size()), node.branches()));
        }

        return node.body() instanceof List<?> ? rows : rows.getFirst();
    }

    private Object grow(Map<?, ?> row, Map<String, Object> values, List<Branch> branches) {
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
