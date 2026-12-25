package bear.mediaquery;

/**
 * Makes an entity from a row. It is a bean, or made as one, so it can take the services an entity needs.
 *
 * @param <R> the record whose components are the columns
 */
@FunctionalInterface
public interface RowFactory<R extends Record, T> {
    T create(R row);
}
