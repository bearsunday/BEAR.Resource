package bear.mediaquery;

import java.util.List;
import java.util.function.IntSupplier;
import org.jspecify.annotations.Nullable;

/** Pages of rows that can be counted and sliced. */
record SlicedPages<T extends @Nullable Object>(int perPage, IntSupplier counter, Slice<T> slice) implements Pages<T> {
    @FunctionalInterface
    interface Slice<T extends @Nullable Object> {
        List<T> rows(int limit, long offset);
    }

    SlicedPages {
        if (perPage < 1) {
            throw new IllegalArgumentException("A page needs at least one row, not " + perPage);
        }
    }

    @Override
    public int count() {
        return counter.getAsInt();
    }

    @Override
    public int last() {
        return Math.max(1, Math.ceilDiv(count(), perPage));
    }

    @Override
    public Page<T> page(int number) {
        var last = last();
        var nearest = Math.clamp(number, 1, last);

        return new Page<>(nearest, last, slice.rows(perPage, (nearest - 1L) * perPage));
    }
}
