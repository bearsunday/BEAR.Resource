package bear.mediaquery;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.core.ResolvableType;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

/** One method of an interface with its SQL, ready to run. */
final class Query {
    private final Method method;
    private final Sql sql;
    private final Class<?> returned;
    private final RowMapper<?> rows;

    /** @param factory null when the row is what the method returns */
    @SuppressWarnings("unchecked")
    Query(Method method, Sql sql, @Nullable RowFactory<?, ?> factory) {
        this.method = method;
        this.sql = sql;
        this.returned = method.getReturnType();
        if (factory == null) {
            var type = ResolvableType.forMethodReturnType(method);
            this.rows = new RowReader((isContainer(returned) ? type.getGeneric(0) : type).toClass());
        } else {
            var row = new RowReader(rowType(factory.getClass()));
            this.rows = (result, number) -> ((RowFactory<Record, ?>) factory).create((Record) java.util.Objects.requireNonNull(row.mapRow(result, number)));
        }
    }

    /** What keeps the method and its SQL from fitting, found without running it. */
    static List<String> problems(Method method, Sql sql) {
        var problems = new ArrayList<String>();
        if (sql.statements().isEmpty()) {
            problems.add("the SQL is empty");

            return problems;
        }

        var names = Binding.names(method);
        for (var name : sql.names()) {
            if (!names.contains(name)) {
                problems.add("no parameter for :" + name);
            }
        }

        var seen = new HashSet<String>();
        for (var name : names) {
            if (!seen.add(name)) {
                problems.add("two parameters are named " + name);
            } else if (!sql.names().contains(name)) {
                problems.add("the SQL has no :" + name);
            }
        }

        if (method.getReturnType() == Pages.class != method.isAnnotationPresent(Pager.class)) {
            problems.add("Pages needs a @Pager, and a @Pager needs Pages");
        }

        if (isRead(method, sql) && sql.statements().size() > 1) {
            problems.add("a read is one statement, not " + sql.statements().size());
        }

        if (isRead(method, sql) && !sql.isSelect() && !sql.isReturning()) {
            problems.add("a write returns void or int, not " + method.getReturnType().getSimpleName());
        }

        var factory = method.getAnnotation(DbQuery.class).factory();
        if (factory != RowFactory.class && !rowType(factory).isRecord()) {
            problems.add(factory.getSimpleName() + " does not say which record its row is");
        }

        return problems;
    }

    @Nullable Object run(JdbcClient jdbc, @Nullable Object[] arguments) {
        var values = Binding.values(method, arguments);
        if (!isRead(method, sql)) {
            var affected = 0;
            for (var statement : sql.statements()) {
                affected = bind(jdbc, statement, values).update();
            }

            return returned == int.class ? affected : null;
        }

        var select = sql.statements().getFirst();
        if (returned == Pages.class) {
            return pages(jdbc, select, values);
        }

        // Not optional(), nor list() of Stream: a value of a row may be NULL
        var found = bind(jdbc, select, values).query(rows).list();
        if (returned == List.class) {
            return found;
        }

        if (found.size() > 1) {
            throw new IllegalStateException(method + " expects one row, not " + found.size());
        }

        var item = found.isEmpty() ? null : found.getFirst();

        return returned == Optional.class ? Optional.ofNullable(item) : item;
    }

    private Pages<?> pages(JdbcClient jdbc, String select, Map<String, @Nullable Object> values) {
        // The line breaks end a comment the SQL may end with
        return new SlicedPages<>(
                method.getAnnotation(Pager.class).value(),
                () -> bind(jdbc, "SELECT COUNT(*) FROM (\n" + select + "\n) AS paged", values).query(Integer.class).single(),
                (limit, offset) -> List.copyOf(
                        bind(jdbc, select + "\n LIMIT " + limit + " OFFSET " + offset, values).query(rows).list()));
    }

    private static JdbcClient.StatementSpec bind(JdbcClient jdbc, String statement, Map<String, @Nullable Object> values) {
        var bound = jdbc.sql(statement);
        for (var name : Sql.parse(statement).names()) {
            bound = bound.param(name, values.get(name));
        }

        return bound;
    }

    /** An int is what a SELECT reads, and otherwise the rows that were affected. */
    private static boolean isRead(Method method, Sql sql) {
        return method.getReturnType() != void.class && (method.getReturnType() != int.class || sql.isSelect());
    }

    private static boolean isContainer(Class<?> type) {
        return type == Optional.class || type == List.class || type == Pages.class;
    }

    private static Class<?> rowType(Class<?> factory) {
        return ResolvableType.forClass(factory).as(RowFactory.class).getGeneric(0).toClass();
    }
}
