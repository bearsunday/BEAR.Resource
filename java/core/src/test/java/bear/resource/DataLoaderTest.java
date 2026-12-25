package bear.resource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/** Blogs have posts, posts have comments and an author, and comments have likes. The tree is the same with loaders and without. */
class DataLoaderTest {
    private static final ParameterConverter CONVERTER =
            (value, type, parameter) -> type == int.class || type == Integer.class ? (Object) Integer.valueOf(value) : value;

    /** What was asked, in order: of a resource, or of a loader. */
    private final List<String> requests = new ArrayList<>();

    record Blog(int id) {
    }

    record Post(int id, int blogId, int authorId) {
    }

    record Comment(int id, int postId) {
    }

    record Like(int id, int commentId, String lang) {
    }

    record Author(int id) {
    }

    /** Post 11 has no comment, and comment 201 no like. */
    private static List<Comment> comments(int postId) {
        return postId == 11 ? List.of() : List.of(new Comment(postId * 10, postId), new Comment(postId * 10 + 1, postId));
    }

    private static List<Like> likes(int commentId, String lang) {
        return commentId == 201 ? List.of() : List.of(new Like(commentId * 10, commentId, lang));
    }

    @ResourceUri("app://self/blogs")
    static class Blogs {
        @Link(rel = "posts", href = "app://self/posts?blogId={id}", crawl = "tree")
        Resource<List<Blog>> onGet() {
            return Resource.ok(List.of(new Blog(1), new Blog(2)));
        }
    }

    @ResourceUri("app://self/posts")
    class Posts {
        @Link(rel = "comments", href = "app://self/comments?postId={id}", crawl = "tree", loader = CommentLoader.class)
        @Link(rel = "author", href = "app://self/author?id={authorId}", crawl = "tree", loader = AuthorLoader.class)
        Resource<List<Post>> onGet(int blogId) {
            requests.add("posts " + blogId);

            return Resource.ok(List.of(new Post(blogId * 10, blogId, 5), new Post(blogId * 10 + 1, blogId, 6)));
        }
    }

    @ResourceUri("app://self/comments")
    class Comments {
        @Link(rel = "likes", href = "app://self/likes?commentId={id}&lang=ja", crawl = "tree", loader = LikeLoader.class)
        Resource<List<Comment>> onGet(int postId) {
            requests.add("comments " + postId);

            return Resource.ok(comments(postId));
        }
    }

    @ResourceUri("app://self/posts")
    class PostsWithoutLoader {
        @Link(rel = "comments", href = "app://self/comments?postId={id}", crawl = "tree")
        @Link(rel = "author", href = "app://self/author?id={authorId}", crawl = "tree")
        Resource<List<Post>> onGet(int blogId) {
            return new Posts().onGet(blogId);
        }
    }

    @ResourceUri("app://self/comments")
    class CommentsWithoutLoader {
        @Link(rel = "likes", href = "app://self/likes?commentId={id}&lang=ja", crawl = "tree")
        Resource<List<Comment>> onGet(int postId) {
            return new Comments().onGet(postId);
        }
    }

    @ResourceUri("app://self/likes")
    class Likes {
        Resource<List<Like>> onGet(int commentId, String lang) {
            requests.add("likes " + commentId);

            return Resource.ok(likes(commentId, lang));
        }
    }

    @ResourceUri("app://self/author")
    class Authors {
        Resource<Author> onGet(int id) {
            requests.add("author " + id);

            return Resource.ok(new Author(id));
        }
    }

    class CommentLoader implements DataLoader<CommentLoader.Key, List<Comment>> {
        record Key(int postId) {
        }

        @Override
        public Map<Key, List<Comment>> load(Set<Key> keys) {
            requests.add("load comments " + keys.stream().map(Key::postId).sorted().toList());

            // As the rows of one IN query are put together: a post without a comment has no entry
            return keys.stream().flatMap(key -> comments(key.postId()).stream())
                    .collect(Collectors.groupingBy(comment -> new Key(comment.postId())));
        }
    }

    class LikeLoader implements DataLoader<LikeLoader.Key, List<Like>> {
        record Key(String lang, int commentId) {
        }

        @Override
        public Map<Key, List<Like>> load(Set<Key> keys) {
            requests.add("load likes " + keys.stream().map(Key::commentId).sorted().toList());

            return keys.stream().flatMap(key -> likes(key.commentId(), key.lang()).stream())
                    .collect(Collectors.groupingBy(like -> new Key(like.lang(), like.commentId())));
        }
    }

    record AuthorKey(int id) {
    }

    /** The key and the body may also be named by a parent. */
    abstract static class AbstractAuthorLoader implements DataLoader<AuthorKey, Author> {
    }

    class AuthorLoader extends AbstractAuthorLoader {
        private Map<AuthorKey, Author> answer = Map.of(new AuthorKey(5), new Author(5), new AuthorKey(6), new Author(6));

        @Override
        public Map<AuthorKey, Author> load(Set<AuthorKey> keys) {
            requests.add("load authors " + keys.stream().map(AuthorKey::id).sorted().toList());

            return answer;
        }
    }

    private final AuthorLoader authors = new AuthorLoader();

    private ResourceRegistry withoutLoader() {
        var registry = new ResourceRegistry();
        registry.register(Blogs.class, Blogs::new);
        registry.register(PostsWithoutLoader.class, PostsWithoutLoader::new);
        registry.register(CommentsWithoutLoader.class, CommentsWithoutLoader::new);
        registry.register(Likes.class, Likes::new);
        registry.register(Authors.class, Authors::new);

        return registry;
    }

    private ResourceRegistry registry() {
        var registry = new ResourceRegistry();
        registry.register(Blogs.class, Blogs::new);
        registry.register(Posts.class, Posts::new);
        registry.register(Comments.class, Comments::new);
        registry.register(Likes.class, Likes::new);
        registry.register(Authors.class, Authors::new);
        registry.registerLoader(CommentLoader.class, CommentLoader::new);
        registry.registerLoader(LikeLoader.class, LikeLoader::new);
        registry.registerLoader(AuthorLoader.class, () -> authors);
        registry.verifyLinks();

        return registry;
    }

    private final ResourceClient client = new ResourceClient(registry(), ResourceClient.Options.of(CONVERTER));

    @Test
    void aLevelIsLoadedAtOnceAndTheTreeIsTheSame() {
        var plain = new ResourceClient(withoutLoader(), ResourceClient.Options.of(CONVERTER)).get("app://self/blogs#link=crawl:tree").content();
        assertThat(requests).hasSize(2 + 4 + 2 + 6);

        requests.clear();
        assertThat(client.get("app://self/blogs#link=crawl:tree").content()).isEqualTo(plain);
        assertThat(requests).containsExactly(
                "posts 1", "posts 2",
                "load comments [10, 11, 20, 21]", "load authors [5, 6]",
                "load likes [100, 101, 200, 201, 210, 211]");
    }

    @Test
    void aRowWithNothingLinkedGetsAnEmptyListOrNull() {
        authors.answer = Map.of(new AuthorKey(5), new Author(5));

        var posts = (List<?>) client.get("app://self/posts?blogId=1#link=crawl:tree").content();
        var second = new HashMap<String, @Nullable Object>(Map.of("id", 11, "blogId", 1, "authorId", 6, "comments", List.of()));
        second.put("author", null);
        assertThat(posts.get(1)).isEqualTo(second);
    }

    @Test
    void withoutRowsNothingIsLoaded() {
        assertThat(client.get("app://self/comments?postId=11#link=crawl:tree").content()).isEqualTo(List.of());
        assertThat(requests).containsExactly("comments 11");
    }

    @Test
    void anAnswerForWhatWasNotAskedIsAnError() {
        authors.answer = Map.of(new AuthorKey(7), new Author(7));

        assertThatThrownBy(() -> client.get("app://self/posts?blogId=1#link=crawl:tree"))
                .isInstanceOf(LinkException.class).hasMessageContaining("AuthorKey[id=7], which was not asked for");
    }

    interface Unregistered extends DataLoader<AuthorKey, Author> {
    }

    @SuppressWarnings("rawtypes")
    interface Untyped extends DataLoader {
    }

    @ResourceUri("app://self/broken")
    static class Broken {
        @Link(rel = "noCrawl", href = "app://self/author{?id}", loader = AuthorLoader.class)
        @Link(rel = "unregistered", href = "app://self/author{?id}", crawl = "tree", loader = Unregistered.class)
        @Link(rel = "untyped", href = "app://self/author{?id}", crawl = "tree", loader = Untyped.class)
        @Link(rel = "otherName", href = "app://self/comments?postId={id}", crawl = "tree", loader = AuthorLoader.class)
        @Link(rel = "tooFew", href = "app://self/likes?commentId={id}", crawl = "tree", loader = LikeLoader.class)
        Resource<Void> onGet() {
            return Resource.empty();
        }
    }

    @Test
    void aLoaderThatDoesNotFitItsLinkIsFoundBeforeTheFirstRequest() {
        var registry = registry();
        registry.register(Broken.class, Broken::new);
        registry.registerLoader(Untyped.class, () -> keys -> Map.of());

        assertThatThrownBy(registry::verifyLinks).isInstanceOf(LinkException.class)
                .hasMessageContaining("rel:noCrawl -> GET app://self/author{?id}: a loader works only in a crawl")
                .hasMessageContaining("Unregistered is registered")
                .hasMessageContaining("Untyped does not say which record its key is")
                .hasMessageContaining("the key of AuthorLoader has [id], and the link has [postId]")
                .hasMessageContaining("the key of LikeLoader has [commentId, lang], and the link has [commentId]");
    }
}
