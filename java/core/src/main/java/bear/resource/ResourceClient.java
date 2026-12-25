package bear.resource;

import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import org.jspecify.annotations.Nullable;

/**
 * Requests resources by URI and follows the links they declare.
 *
 * <p>The client of an application follows GET links only: a URI alone never changes anything. {@link #followingWrites()}
 * gives another client, for a test or a story, which does what a user of the application does.
 */
public final class ResourceClient {
    /** How a client works. */
    public static final class Options {
        final ParameterConverter converter;
        final BodyTree trees;
        private final ResourceObserver observer;
        private final Executor embeds;

        private Options(ParameterConverter converter, BodyTree trees, ResourceObserver observer, Executor embeds) {
            this.converter = converter;
            this.trees = trees;
            this.observer = observer;
            this.embeds = embeds;
        }

        /** Nothing more than the application needs: no observer, and one embed after another. */
        public static Options of(ParameterConverter converter) {
            return new Options(converter, BodyTree.RECORDS, ResourceObserver.NONE, Runnable::run);
        }

        /** Turns a body into what a tree or a new link can add to. */
        public Options withTrees(BodyTree trees) {
            return new Options(converter, trees, observer, embeds);
        }

        public Options withObserver(ResourceObserver observer) {
            return new Options(converter, trees, observer, embeds);
        }

        /** The observer it has, for a module that puts its own around it. */
        public ResourceObserver observer() {
            return observer;
        }

        /** What runs the embeds, for a module that puts its own around it. */
        public Executor embeds() {
            return embeds;
        }

        /**
         * @param embeds runs the embeds of one resource. {@code Runnable::run} requests one after another, in the
         *     transaction and with the thread-bound state of the caller; another executor requests them at once. An embed
         *     waits for the embeds inside it, so that executor must not have a limit of threads: one for each task, as
         *     virtual threads are.
         */
        public Options withEmbeds(Executor embeds) {
            return new Options(converter, trees, observer, embeds);
        }
    }

    private final ResourceRegistry registry;
    private final Options options;

    /** Whether it follows every link with the method it declares, and the Location of a 201 or a 303. */
    private final boolean writes;

    public ResourceClient(ResourceRegistry registry, Options options) {
        this(registry, options, false);
    }

    private ResourceClient(ResourceRegistry registry, Options options, boolean writes) {
        this.registry = registry;
        this.options = options;
        this.writes = writes;
    }

    /**
     * Another client of the same resources, which follows links as a user does: with the method they declare, and then to
     * the Location of a 201 or a 303. This one, and the pages that have it, go on as before.
     */
    public ResourceClient followingWrites() {
        return new ResourceClient(registry, options, true);
    }

    /** As {@link #followingWrites()}, for a story: the observer sees what it does in order, one embed after another. */
    public ResourceClient followingWrites(ResourceObserver observer) {
        return new ResourceClient(registry, options.withObserver(observer).withEmbeds(Runnable::run), true);
    }

    /**
     * The client of an application without a container: {@code ResourceClient.of(new Todos(store), new Todo(store))}.
     *
     * <p>It takes the types {@link JdkConverter} knows. For anything else, such as a resource that asks for the client
     * itself, put together a {@link ResourceRegistry} and {@link Options}.
     *
     * @param parts the {@link ResourceUri} objects, and the {@link DataLoader}s their links name
     *
     * @throws LinkException when a link or an embed is broken, as {@link ResourceRegistry#verifyLinks()} tells
     */
    public static ResourceClient of(Object... parts) {
        var registry = new ResourceRegistry();
        for (var part : parts) {
            if (!(part instanceof DataLoader<?, ?>)) {
                registry.register(part.getClass(), () -> part);
            }
        }

        for (var loader : registry.loadersOfLinks()) {
            for (var part : parts) {
                if (loader.isInstance(part)) {
                    registerLoader(registry, loader, part);
                }
            }
        }

        registry.verifyLinks();

        return new ResourceClient(registry, Options.of(new JdkConverter()));
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void registerLoader(ResourceRegistry registry, Class<? extends DataLoader> type, Object loader) {
        registry.registerLoader((Class) type, () -> (DataLoader) loader);
    }

    public Response get(String uri) {
        return request(Method.GET, uri);
    }

    public Response request(Method method, String uri) {
        return request(method, uri, Map.of());
    }

    /** @param query added to the parameters of the URI; a collection is a list, a record in it is a row, and a null value is not sent */
    public Response request(Method method, String uri, Map<String, ? extends @Nullable Object> query) {
        return request(method, uri, query, Map.of());
    }

    /** @param files sent with the first request that writes: the request itself, or the first such link */
    public Response request(Method method, String uri, Map<String, ? extends @Nullable Object> query, Map<String, UploadedFile> files) {
        var request = AppUri.parse(uri).withQuery(query);
        var upload = new Upload(files);
        if (request.links().isEmpty()) {
            return invoke(method, request, upload.takeFor(method));
        }

        var scope = options.observer.linkRequest(method, request, request.links());
        try {
            var response = follow(method, request, upload);
            scope.close(response.code());

            return response;
        } catch (RuntimeException e) {
            scope.fail(e);

            throw e;
        }
    }

    /** Follows a link of the response as {@link #follow(Response, String, Map)} does, with the values of the response alone. */
    public Response follow(Response response, String rel) {
        return follow(response, rel, Map.of());
    }

    /**
     * Requests what a link of the response leads to, with the method it declares, also when that writes: the rel is
     * written in the program, unlike one in a URI. The answer is that of the resource, as of {@link #request}.
     *
     * @param values added to those the link takes from the response, or in their place
     *
     * @throws LinkException when the response has no such link, or its state withholds it
     */
    public Response follow(Response response, String rel, Map<String, ? extends @Nullable Object> values) {
        var link = link(response, rel);

        return locate(invoke(link.method(), target(link, response, values)));
    }

    /** Files a user has chosen, which go with one request. */
    private static final class Upload {
        private Map<String, UploadedFile> files;

        Upload(Map<String, UploadedFile> files) {
            this.files = files;
        }

        Map<String, UploadedFile> takeFor(Method method) {
            if (method == Method.GET || method == Method.DELETE) {
                return Map.of();
            }

            var taken = files;
            files = Map.of();

            return taken;
        }
    }

    private Response follow(Method method, AppUri request, Upload upload) {
        var current = locate(invoke(method, request, upload.takeFor(method)));
        for (var step : request.links()) {
            if (current.resource().isError()) {
                return current;
            }

            current = switch (step.type()) {
                case SELF -> locate(follow(step, current, upload));
                case NEW -> add(step.rel(), current, locate(follow(step, current, upload)));
                case CRAWL -> crawl(step.rel(), current);
            };
        }

        return current;
    }

    private Response crawl(String name, Response current) {
        return new Crawler(name, registry, options, uri -> invoke(Method.GET, uri)).tree(current);
    }

    /**
     * As in a tree: what is not there is null or an empty list, and any other refusal to read is the answer. A write that
     * is refused is added, as the user who tried it is still where they were; one that fails, or that nothing takes, is
     * the answer. HttpStoryRunner of the story module ends in the same places.
     */
    private Response add(String rel, Response current, Response linked) {
        var refused = linked.method() != Method.GET && linked.code() < 500 && linked.code() != 404 && linked.code() != 405;
        if (linked.resource().isError() && !linked.isAbsent() && !refused) {
            return linked;
        }

        if (!(options.trees.of(current.content()) instanceof Map<?, ?> map)) {
            throw new LinkException(current.uri() + " has no names and values to add rel:" + rel + " to");
        }

        var body = new LinkedHashMap<Object, @Nullable Object>(map);
        body.put(rel, linked.isAbsent() ? registry.get(linked.uri().base()).none() : options.trees.of(linked.content()));

        return current.withBody(body);
    }

    private Response follow(LinkStep step, Response current, Upload upload) {
        var link = link(current, step.rel());
        if (!writes && link.method() != Method.GET) {
            throw new LinkException("rel:%s is a %s link; this client follows only GET links".formatted(link.rel(), link.method()));
        }

        return invoke(link.method(), target(link, current, step.query()), upload.takeFor(link.method()));
    }

    private static Link link(Response current, String rel) {
        for (var link : current.links()) {
            if (link.rel().equals(rel)) {
                return link;
            }
        }

        throw new LinkException(current.resource().withheld().contains(rel)
                ? "%s %s withholds rel:%s in this state".formatted(current.method(), current.uri(), rel)
                : "%s %s has no link rel:%s. It has %s".formatted(
                        current.method(), current.uri(), rel, current.links().stream().map(Link::rel).toList()));
    }

    private static AppUri target(Link link, Response current, Map<String, ? extends @Nullable Object> chosen) {
        return LinkTemplate.parse(link.href()).expand(BodyValues.of(current.origin()), chosen);
    }

    /** The response itself, or the resource the Location of a 201 or a 303 names. */
    private Response locate(Response response) {
        if (!writes || response.code() != 303 && response.code() != 201) {
            return response;
        }

        var location = response.resource().location();
        if (location == null) {
            if (response.code() == 201) {
                return response;
            }

            throw new LinkException(response.uri() + " answered 303 without a Location");
        }

        var located = invoke(Method.GET, response.uri().locate(location));
        if (located.code() == 303) {
            throw new LinkException(located.uri() + ", the Location of " + response.uri() + ", redirects again");
        }

        return located;
    }

    private Response invoke(Method method, AppUri uri) {
        return invoke(method, uri, Map.of());
    }

    private Response invoke(Method method, AppUri uri, Map<String, UploadedFile> files) {
        var scope = options.observer.resourceRequest(method, uri);
        try {
            var entry = registry.get(uri.base());
            var resource = call(entry, entry.handler(method), uri.query(), files);
            var response = checked(embed(new Response(method, uri, resource, entry.links(method), Map.of()), entry));
            scope.close(response.code());

            return response;
        } catch (RuntimeException e) {
            scope.fail(e);

            throw e;
        }
    }

    /** A misspelled rel would offer what the state does not allow. */
    private static Response checked(Response response) {
        var rels = response.declared().stream().map(Link::rel).toList();
        for (var rel : response.resource().withheld()) {
            if (!response.resource().isError() && !rels.contains(rel)) {
                throw new LinkException("%s %s withholds rel:%s, which it does not declare. It has %s"
                        .formatted(response.method(), response.uri(), rel, rels));
            }
        }

        return response;
    }

    private Response embed(Response response, ResourceRegistry.Entry entry) {
        var embeds = entry.embeds(response.method());
        if (embeds.isEmpty() || response.code() >= 300) {
            return response;
        }

        // As the method got them: with the values the request left to @Default
        var values = new HashMap<String, Object>(BodyValues.of(response.content()));
        values.putAll(Arguments.defaults(entry.handler(response.method())));
        // A name the method does not take is not one of its values: a request must not choose what is embedded with it
        values.putAll(Arguments.given(entry.handler(response.method()), response.uri().query()));

        var embedded = new LinkedHashMap<String, Response>();
        var uris = new LinkedHashMap<String, AppUri>();
        for (var embed : embeds) {
            var uri = LinkTemplate.parse(embed.src()).expand(values);
            // An article without an author has none to embed. A page without its self is what its request left out
            if (embed.rel().equals(Embed.SELF) || registry.get(uri.base()).isFilled(Method.GET, uri)) {
                uris.put(embed.rel(), uri);
            }
        }

        var requests = request(uris.values()).iterator();
        uris.keySet().forEach(rel -> embedded.put(rel, requests.next()));
        var self = embedded.remove(Embed.SELF);
        var state = response.resource();
        var links = new ArrayList<>(response.declared());
        if (self != null) {
            self.embedded().forEach(embedded::putIfAbsent);
            var own = links.stream().map(Link::rel).toList();
            self.declared().stream().filter(link -> !own.contains(link.rel())).forEach(links::add);
            state = self.resource().withhold(state.withheld().toArray(String[]::new));
        }

        var headers = AnswerHeaders.of(response.resource(), self == null ? null : self.resource(), embedded.values());

        return new Response(response.method(), response.uri(), state.withHeaders(headers), links, embedded);
    }

    private List<Response> request(Collection<AppUri> uris) {
        var requests = uris.stream()
                .map(uri -> CompletableFuture.supplyAsync(() -> invoke(Method.GET, uri), options.embeds))
                .toList();
        try {
            return requests.stream().map(CompletableFuture::join).toList();
        } catch (CompletionException e) {
            throw e.getCause() instanceof RuntimeException cause ? cause : e;
        }
    }

    private Resource<?> call(ResourceRegistry.Entry entry, java.lang.reflect.Method handler, Map<String, Object> query, Map<String, UploadedFile> files) {
        try {
            return (Resource<?>) handler.invoke(entry.instance().get(), Arguments.of(handler, query, files, options.converter));
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException cause) {
                throw cause;
            }

            if (e.getCause() instanceof Error error) {
                throw error;
            }

            throw new ResourceException(500, handler + " failed", e.getCause());
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }
}
