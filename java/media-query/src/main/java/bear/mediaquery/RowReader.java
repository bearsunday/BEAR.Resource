package bear.mediaquery;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.RecordComponent;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.JdbcUtils;

/** Reads a row as a record, whose component {@code dueDate} is the column {@code due_date}, or as its only column. */
final class RowReader implements RowMapper<Object> {
    private final Class<?> type;
    private final RecordComponent @Nullable [] components;
    private final @Nullable Constructor<?> constructor;

    RowReader(Class<?> type) {
        this.type = type;
        this.components = type.getRecordComponents();
        this.constructor = components == null ? null : constructor(type, components);
    }

    @Override
    public @Nullable Object mapRow(ResultSet row, int number) throws SQLException {
        if (components == null || constructor == null) {
            if (row.getMetaData().getColumnCount() != 1) {
                throw new IllegalStateException("A " + type.getSimpleName() + " is one column, not " + row.getMetaData().getColumnCount());
            }

            return Values.fromDb(row.getObject(1), type, "The column");
        }

        var columns = columns(row);
        var values = new @Nullable Object[components.length];
        for (var i = 0; i < components.length; i++) {
            var where = type.getSimpleName() + '.' + components[i].getName();
            var index = columns.get(components[i].getName().toLowerCase(java.util.Locale.ROOT));
            if (index == null) {
                throw new IllegalStateException("No column for " + where + ". The columns are " + columns.keySet());
            }

            values[i] = Values.fromDb(row.getObject(index), components[i].getType(), where);
        }

        try {
            return constructor.newInstance(values);
        } catch (InvocationTargetException e) {
            throw e.getCause() instanceof RuntimeException cause ? cause : new IllegalStateException(e.getCause());
        } catch (InstantiationException | IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Map<String, Integer> columns(ResultSet row) throws SQLException {
        var metaData = row.getMetaData();
        var columns = new HashMap<String, Integer>();
        for (var i = 1; i <= metaData.getColumnCount(); i++) {
            columns.putIfAbsent(JdbcUtils.lookupColumnName(metaData, i).replace("_", "").toLowerCase(java.util.Locale.ROOT), i);
        }

        return columns;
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
