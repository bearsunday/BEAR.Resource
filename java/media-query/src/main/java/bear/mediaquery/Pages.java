package bear.mediaquery;

import java.util.List;

/** The rows of a query, a page at a time. Nothing is read before it is asked for. */
public interface Pages<T> {
    /** All rows. */
    int count();

    /** The number of the last page, which is 1 when there are no rows. */
    int last();

    /** The page of the number, or the first or the last one when there is no such page. */
    Page<T> page(int number);

    /** The pages of rows that are in memory, for a Fake. */
    static <T> Pages<T> of(List<T> rows, int perPage) {
        var copy = List.copyOf(rows);

        return new SlicedPages<>(perPage, copy::size, (limit, offset) -> copy.stream().skip(offset).limit(limit).toList());
    }
}
