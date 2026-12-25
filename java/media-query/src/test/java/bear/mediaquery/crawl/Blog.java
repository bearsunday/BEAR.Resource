package bear.mediaquery.crawl;

import static java.util.stream.Collectors.groupingBy;

import bear.mediaquery.DbQuery;
import bear.resource.DataLoader;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.stereotype.Component;

/** Reads the comments of every post with one {@code IN (:postIds)}. */
@SpringBootApplication
public class Blog {
    record Post(int id) {
    }

    record Comment(int id, int postId, String body) {
    }

    public interface CommentQuery {
        @DbQuery("comment_list_by_post")
        List<Comment> listByPost(int postId);

        @DbQuery("comment_list_by_posts")
        List<Comment> listByPosts(List<Integer> postIds);
    }

    @ResourceUri("app://self/posts")
    static class Posts {
        @Link(rel = "comments", href = "app://self/comments?postId={id}", crawl = "tree", loader = CommentLoader.class)
        Resource<List<Post>> onGet() {
            return Resource.ok(List.of(new Post(1), new Post(2), new Post(3)));
        }
    }

    @ResourceUri("app://self/posts-without-loader")
    static class PostsWithoutLoader {
        @Link(rel = "comments", href = "app://self/comments?postId={id}", crawl = "tree")
        Resource<List<Post>> onGet() {
            return new Posts().onGet();
        }
    }

    @ResourceUri("app://self/comments")
    static class Comments {
        private final CommentQuery comments;

        Comments(CommentQuery comments) {
            this.comments = comments;
        }

        Resource<List<Comment>> onGet(int postId) {
            return Resource.ok(comments.listByPost(postId));
        }
    }

    @Component
    static class CommentLoader implements DataLoader<CommentLoader.Key, List<Comment>> {
        record Key(int postId) {
        }

        private final CommentQuery comments;

        CommentLoader(CommentQuery comments) {
            this.comments = comments;
        }

        @Override
        public Map<Key, List<Comment>> load(Set<Key> keys) {
            return comments.listByPosts(keys.stream().map(Key::postId).toList()).stream()
                    .collect(groupingBy(comment -> new Key(comment.postId())));
        }
    }
}
