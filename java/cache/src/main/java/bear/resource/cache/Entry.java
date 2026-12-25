package bear.resource.cache;

import bear.resource.Resource;
import java.io.Serializable;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * A kept state.
 *
 * @param versions the version each tag had before the state was read. The entry is good while all of them are the same
 * @param complete whether the versions cover all that is embedded too, so that an ETag can stand for the whole answer
 */
record Entry(int code, Map<String, String> headers, @Nullable Object body, Map<String, String> versions, boolean complete, Set<String> withheld)
        implements Serializable {
    Resource<?> resource() {
        return new Resource<>(code, headers, body, null, withheld);
    }
}
