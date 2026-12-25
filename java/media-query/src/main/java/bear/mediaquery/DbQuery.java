package bear.mediaquery;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Answers a method of an interface with the SQL file {@code <value>.sql}, whose {@code :name}s are its parameters.
 *
 * <p>The return type says what the SQL gives: an {@code Optional}, {@code @Nullable} or {@code List} of a record, whose
 * components are the columns, or of a single value; {@link Pages} with a {@link Pager}; and for a write {@code void} or
 * the {@code int} rows its last statement affected. An {@code int} of 0 always means that no statement affected a row: when
 * the last one did not but another did, the call fails.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface DbQuery {
    /** The name of the SQL file without its extension. */
    String value();

    /** Makes what the method returns from a row. The default leaves it to the columns. */
    @SuppressWarnings("rawtypes")
    Class<? extends RowFactory> factory() default RowFactory.class;
}
