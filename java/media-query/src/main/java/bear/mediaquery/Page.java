package bear.mediaquery;

import java.util.List;

/**
 * @param number the number of the page there is, which may not be the one asked for
 * @param last the number of the last page
 */
public record Page<T>(int number, int last, List<T> items) {
    public Page {
        items = List.copyOf(items);
    }
}
