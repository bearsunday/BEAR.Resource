package bear.resource;

import java.util.Map;
import java.util.Set;

/**
 * Reads in one go what a {@link Link#crawl() crawl} link leads to from every row, in place of one request for each row.
 *
 * <pre>{@code
 * class CommentLoader implements DataLoader<CommentLoader.Key, List<Comment>> {
 *     record Key(int postId) {
 *     }
 *
 *     public Map<Key, List<Comment>> load(Set<Key> keys) {
 *         return query.listByPosts(keys.stream().map(Key::postId).toList()).stream()
 *                 .collect(groupingBy(comment -> new Key(comment.postId())));
 *     }
 * }
 * }</pre>
 *
 * <p>The linked resource is not called, so what is declared on its method, such as who may read it, is not checked.
 *
 * @param <K> the parameters of the link: a component for each, of the same name. It takes the values as a resource method does.
 * @param <V> the body the linked resource has for one key
 */
@FunctionalInterface
public interface DataLoader<K extends Record, V> {
    /**
     * @param keys what the rows ask for, each once and never none
     *
     * @return the body for each key. A key may be left out: its row gets an empty list when V is a List, and null
     *         otherwise. A key that was not asked for is an error, as it comes from matching by the wrong value.
     */
    Map<K, V> load(Set<K> keys);
}
