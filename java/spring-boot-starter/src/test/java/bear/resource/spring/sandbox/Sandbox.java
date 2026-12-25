package bear.resource.spring.sandbox;

import bear.resource.DataLoader;
import bear.resource.Embed;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.stereotype.Component;

/** The resources of {@code tests/Fake/FakeVendor/Sandbox} that {@code conformance.json} has answers of. */
@SpringBootApplication
public class Sandbox {
    record Blog(int id, String name) {
    }

    @ResourceUri("app://self/blog")
    static class BlogResource {
        @Link(rel = "post", href = "app://self/marshal/post?blog_id={id}", crawl = "tree")
        Resource<Blog> onGet(int id) {
            return Resource.ok(new Blog(id, id == 11 ? "Athos blog" : "Porthos blog"));
        }
    }

    record Post(String id, String author_id, String body) {
    }

    @ResourceUri("app://self/marshal/post")
    static class PostResource {
        @Link(rel = "meta", href = "app://self/marshal/meta?post_id={id}", crawl = "tree")
        @Link(rel = "tag", href = "app://self/marshal/tag?post_id={id}", crawl = "tree")
        Resource<Object> onGet(int blog_id) {
            return Resource.ok(blog_id == 11
                    ? new Post("1", "1", "Anna post #1")
                    : Stream.of("6", "7", "8").map(id -> new Post(id, "3", "Porthos post #1")).toList());
        }
    }

    record Meta(String id, String post_id, String data) {
    }

    @ResourceUri("app://self/marshal/meta")
    static class MetaResource {
        Resource<List<Meta>> onGet(String post_id) {
            return Resource.ok(List.of(new Meta(post_id, post_id, "meta " + post_id)));
        }
    }

    record Tag(String id, String post_id, String tag_id) {
    }

    @ResourceUri("app://self/marshal/tag")
    static class TagResource {
        private static final List<Tag> TAGS = List.of(
                new Tag("1", "1", "1"), new Tag("2", "1", "2"), new Tag("11", "6", "1"), new Tag("12", "7", "2"), new Tag("13", "8", "3"));

        @Link(rel = "tag_name", href = "app://self/marshal/tag/name?tag_id={tag_id}", crawl = "tree")
        @Link(rel = "tag_type", href = "app://self/marshal/tag/type?tag_type=1", crawl = "tree")
        Resource<List<Tag>> onGet(String post_id) {
            return Resource.ok(TAGS.stream().filter(tag -> tag.post_id().equals(post_id)).toList());
        }
    }

    record Name(String id, String name) {
    }

    @ResourceUri("app://self/marshal/tag/name")
    static class NameResource {
        Resource<List<Name>> onGet(String tag_id) {
            return Resource.ok(Stream.of(new Name("1", "zim"), new Name("2", "dib"), new Name("3", "gir"))
                    .filter(name -> name.id().equals(tag_id)).toList());
        }
    }

    @ResourceUri("app://self/marshal/tag/type")
    static class TypeResource {
        Resource<List<String>> onGet(String tag_type) {
            return Resource.ok(List.of("type" + tag_type));
        }
    }

    @ResourceUri("app://self/bird/canary")
    static class CanaryResource {
        @Link(rel = "friend", href = "app://self/bird/friend")
        Resource<Map<String, String>> onGet() {
            return Resource.ok(Map.of("name", "chill kun"));
        }
    }

    @ResourceUri("app://self/bird/sparrow")
    static class SparrowResource {
        Resource<Map<String, String>> onGet(String id) {
            return Resource.ok(Map.of("sparrow_id", id));
        }
    }

    @ResourceUri("app://self/bird/birds")
    static class BirdsResource {
        @Embed(rel = "bird1", src = "app://self/bird/canary")
        @Embed(rel = "bird2", src = "app://self/bird/sparrow{?id}")
        @Link(rel = "bird3", href = "app://self/bird/suzume")
        Resource<Void> onGet(String id) {
            return Resource.empty();
        }
    }

    @ResourceUri("app://self/bird/embed-birds")
    static class EmbedBirdsResource {
        @Embed(rel = "birds", src = "app://self/bird/birds{?id}")
        Resource<Void> onGet(String id) {
            return Resource.empty();
        }
    }

    @ResourceUri("app://self/bird/self-link")
    static class SelfLinkResource {
        @Embed(rel = Embed.SELF, src = "app://self/bird/child{?id}")
        Resource<Void> onGet(String id) {
            return Resource.empty();
        }
    }

    @ResourceUri("app://self/bird/child")
    static class ChildResource {
        Resource<Map<String, String>> onGet(String id) {
            return new Resource<>(100, Map.of(), Map.of("id", id), null);
        }
    }

    /** PHP has no such resources and finds out only when the link is followed; here an application does not start without them. */
    @ResourceUri("app://self/bird/friend")
    static class FriendResource {
        Resource<Void> onGet() {
            return Resource.empty();
        }
    }

    @ResourceUri("app://self/bird/suzume")
    static class SuzumeResource {
        Resource<Void> onGet() {
            return Resource.empty();
        }
    }

    record Article(int id, String title) {
    }

    @ResourceUri("app://self/batch/article")
    static class ArticleResource {
        @Link(rel = "comment", href = "app://self/batch/comment?article_id={id}", crawl = "comment-tree")
        Resource<Article> onGet(int id) {
            return Resource.ok(new Article(id, "Article " + id));
        }
    }

    record Comment(int id, int article_id, String body) {
    }

    @ResourceUri("app://self/batch/comment")
    static class CommentResource {
        @Link(rel = "like", href = "app://self/batch/like?comment_id={id}", crawl = "comment-tree", loader = LikeLoader.class)
        Resource<List<Comment>> onGet(int article_id) {
            return Resource.ok(Stream.of(10, 11, 12, 20).filter(id -> id / 10 == article_id)
                    .map(id -> new Comment(id, article_id, "Comment " + id)).toList());
        }
    }

    record Like(int id, int comment_id, String user_id) {
    }

    @ResourceUri("app://self/batch/like")
    static class LikeResource {
        Resource<List<Like>> onGet(int comment_id) {
            throw new IllegalStateException("The loader reads the likes");
        }
    }

    @Component
    static class LikeLoader implements DataLoader<LikeLoader.Key, List<Like>> {
        record Key(int comment_id) {
        }

        private static final List<Like> LIKES = List.of(
                new Like(100, 10, "user1"), new Like(101, 10, "user2"), new Like(110, 11, "user3"),
                new Like(120, 12, "user4"), new Like(121, 12, "user5"), new Like(122, 12, "user6"), new Like(200, 20, "user7"));

        @Override
        public Map<Key, List<Like>> load(Set<Key> keys) {
            return LIKES.stream().filter(like -> keys.contains(new Key(like.comment_id())))
                    .collect(Collectors.groupingBy(like -> new Key(like.comment_id())));
        }
    }
}
