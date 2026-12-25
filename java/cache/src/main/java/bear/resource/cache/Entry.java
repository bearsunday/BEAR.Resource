package bear.resource.cache;

import bear.resource.Resource;
import java.io.Serializable;
import java.util.Map;

/**
 * A kept state.
 *
 * @param versions the version each tag had before the state was read. The entry is good while all of them are the same
 * @param complete whether the versions cover all that is embedded too, so that an ETag can stand for the whole answer
 */
record Entry(Resource<?> resource, Map<String, String> versions, boolean complete) implements Serializable {
}
