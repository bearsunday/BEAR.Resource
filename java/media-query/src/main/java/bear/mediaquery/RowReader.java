package bear.mediaquery;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.RecordComponent;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.support.JdbcUtils;

/** Reads rows as records, whose component {@code dueDate} is the column {@code due_date}, or as their only column. */
final class RowReader implements ResultSetExtractor<List<@Nullable Object>> {
    private final Class<?> type;
    private final RecordComponent @Nullable [] components;
    private final @Nullable Constructor<?> constructor;
    private final Function<@Nullable Object, @Nullable Object> made;

    /** @param made makes what is returned of a row */
    RowReader(Class<?> type, Function<@Nullable Object, @Nullable Object> made) {
        this.type = type;
        this.components = type.getRecordComponents();
        this.constructor = components == null ? null : constructor(type, components);
        this.made = made;
    }

    /** The columns are looked up before there is a row, so that a wrong one is found without data. */
    @Override
    public List<@Nullable Object> extractData(ResultSet rows) throws SQLException {
        var metaData = rows.getMetaData();
        var columns = components == null ? null : columns(metaData, components);
        if (columns == null && metaData.getColumnCount() != 1) {
            throw new IllegalStateException("A " + type.getSimpleName() + " is one column, not " + metaData.getColumnCount());
        }

        var found = new ArrayList<@Nullable Object>();
        while (rows.next()) {
            found.add(made.apply(columns == null ? Values.read(rows, 1, type, "The column") : record(rows, columns)));
        }

        return found;
    }

    private Object record(ResultSet row, int[] columns) throws SQLException {
        var values = new @Nullable Object[columns.length];
        for (var i = 0; i < columns.length; i++) {
            values[i] = Values.read(row, columns[i], components[i].getType(), type.getSimpleName() + '.' + components[i].getName());
        }

        try {
            return constructor.newInstance(values);
        } catch (InvocationTargetException e) {
            throw e.getCause() instanceof RuntimeException cause ? cause : new IllegalStateException(e.getCause());
        } catch (InstantiationException | IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The column of each component. */
    private int[] columns(ResultSetMetaData metaData, RecordComponent[] components) throws SQLException {
        var names = new ArrayList<String>();
        for (var i = 1; i <= metaData.getColumnCount(); i++) {
            names.add(JdbcUtils.lookupColumnName(metaData, i));
        }

        var normalized = names.stream().map(RowReader::normalize).toList();
        var columns = new int[components.length];
        for (var i = 0; i < components.length; i++) {
            var name = normalize(components[i].getName());
            var index = normalized.indexOf(name);
            if (index < 0 || index != normalized.lastIndexOf(name)) {
                throw new IllegalStateException((index < 0 ? "No column for " : "More than one column for ")
                        + type.getSimpleName() + '.' + components[i].getName() + ". The columns are " + names);
            }

            columns[i] = index + 1;
        }

        return columns;
    }

    private static String normalize(String name) {
        return name.replace("_", "").toLowerCase(Locale.ROOT);
    }

    private static Constructor<?> constructor(Class<?> type, RecordComponent[] components) {
        try {
            var constructor = type.getDeclaredConstructor(Arrays.stream(components).map(RecordComponent::getType).toArray(Class<?>[]::new));
            constructor.setAccessible(true);

            return constructor;
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }
}
