package todo.domain;

import java.util.List;

public record Page<T>(int number, int last, List<T> items) {
    /** The number of the page to show: the nearest one there is. */
    static int nearest(int number, int last) {
        return Math.clamp(number, 1, last);
    }

    static int last(int count, int size) {
        return Math.max(1, Math.ceilDiv(count, size));
    }
}
