package bear.mediaquery;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * @param number the number of the page there is, which may not be the one asked for
 * @param last the number of the last page
 */
public record Page<T extends @Nullable Object>(int number, int last, List<T> items) {
    public Page {
        items = Collections.unmodifiableList(new ArrayList<>(items));
    }
}
