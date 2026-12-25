package bear.mediaquery;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.core.ResolvableType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.util.ClassUtils;

/** One method of an interface with its SQL, ready to run. */
final class Query {
    private final Method method;
    private final Sql sql;
    private final Class<?> returned;
    private final RowReader rows;

    /** @param factory null when the row is what the method returns */
    @SuppressWarnings("unchecked")
    Query(Method method, Sql sql, @Nullable RowFactory<?, ?> factory) {
        this.method = method;
        this.sql = sql;
        this.returned = method.getReturnType();
        this.rows = factory == null
                ? new RowReader(rowType(method), row -> row)
                : new RowReader(rowType(factory.getClass()), row -> ((RowFactory<Record, ?>) factory).create((Record) java.util.Objects.requireNonNull(row)));
    }

    /** What keeps the method and its SQL from fitting, found without running it. */
    static List<String> problems(Method method, Sql sql) {
        var problems = new ArrayList<String>();
        if (sql.statements().isEmpty()) {
            problems.add("the SQL is empty");

            return problems;
        }

        if (!sql.statements().stream().allMatch(Sql.Statement::closed)) {
            problems.add("a quote or a comment is not closed, or it is \\', $$ or a comment in a comment, which is not read here");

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

        if (isRead(method, sql)) {
            problems.addAll(readProblems(method, sql));
        } else {
            for (var i = 0; i < sql.statements().size(); i++) {
                if (sql.statements().get(i).givesRows()) {
                    problems.add("nothing reads the rows of statement " + (i + 1));
                }
            }
        }

        var pager = method.getAnnotation(Pager.class);
        if (method.getReturnType() == Pages.class != (pager != null)) {
            problems.add("Pages needs a @Pager, and a @Pager needs Pages");
        } else if (pager != null) {
            problems.addAll(pageProblems(pager, sql.statements().getFirst()));
        }

        var factory = method.getAnnotation(DbQuery.class).factory();
        if (factory != RowFactory.class) {
            problems.addAll(factoryProblems(method, sql, factory));
        }

        return problems;
    }

    private static List<String> readProblems(Method method, Sql sql) {
        var problems = new ArrayList<String>();
        if (sql.statements().size() > 1) {
            problems.add("a read is one statement, not " + sql.statements().size());
        } else if (sql.statements().getFirst().isWrite()) {
            problems.add("a write returns void or int, not " + method.getReturnType().getSimpleName());
        }

        if (method.getAnnotation(DbQuery.class).factory() == RowFactory.class) {
            var type = rowType(method);
            if (type.isRecord()) {
                problems.addAll(componentProblems(type));
            } else if (!isValue(type)) {
                problems.add(type.getSimpleName() + " is neither a record nor a value");
            }
        }

        return problems;
    }

    private static List<String> pageProblems(Pager pager, Sql.Statement select) {
        var problems = new ArrayList<String>();
        if (pager.value() < 1) {
            problems.add("a page needs at least one row, not " + pager.value());
        }

        if (select.words().contains("RETURNING")) {
            problems.add("a @Pager needs a SELECT");
        }

        if (select.words().stream().anyMatch(Set.of("LIMIT", "FETCH", "FOR")::contains)) {
            problems.add("a @Pager adds its own LIMIT, so the SQL ends with ORDER BY");
        }

        if (!select.words().contains("ORDER")) {
            problems.add("a @Pager needs an ORDER BY, without which a row can be on two pages or on none");
        }

        return problems;
    }

    private static List<String> factoryProblems(Method method, Sql sql, Class<?> factory) {
        if (!isRead(method, sql)) {
            return List.of("a write has no row for " + factory.getSimpleName());
        }

        if (!rowType(factory).isRecord()) {
            return List.of(factory.getSimpleName() + " does not say which record its row is");
        }

        var problems = componentProblems(rowType(factory));
        var made = ResolvableType.forClass(factory).as(RowFactory.class).getGeneric(1).resolve();
        if (made != null && !ClassUtils.isAssignable(rowType(method), made)) {
            problems.add(factory.getSimpleName() + " makes a " + made.getSimpleName() + ", not a " + rowType(method).getSimpleName());
        }

        return problems;
    }

    private static List<String> componentProblems(Class<?> row) {
        var problems = new ArrayList<String>();
        for (var component : row.getRecordComponents()) {
            if (!isValue(component.getType())) {
                problems.add(row.getSimpleName() + '.' + component.getName() + " is a " + component.getType().getSimpleName() + ", which no column is");
            }
        }

        return problems;
    }

    /** What a column can be. A class that is not known here can be what the driver gives, like a UUID. */
    private static boolean isValue(Class<?> type) {
        return type == byte[].class
                || type != void.class && type != Object.class && type != Optional.class
                        && !type.isInterface() && !type.isArray() && !type.isRecord();
    }

    @Nullable Object run(JdbcClient jdbc, @Nullable Object[] arguments) {
        var values = Binding.values(method, arguments);
        if (!isRead(method, sql)) {
            return write(jdbc, values);
        }

        var select = sql.statements().getFirst();
        if (returned == Pages.class) {
            return pages(jdbc, select, values);
        }

        // Not optional(), nor list() of Stream: a value of a row may be NULL
        var found = bind(jdbc, select, select.text(), values).query(rows);
        if (returned == List.class) {
            return found;
        }

        if (found.size() > 1) {
            throw new IllegalStateException(method + " expects one row, not " + found.size());
        }

        if (found.isEmpty() && returned.isPrimitive()) {
            throw new IllegalStateException(method + " found no row, which a " + returned + " cannot be");
        }

        var item = found.isEmpty() ? null : found.getFirst();

        return returned == Optional.class ? Optional.ofNullable(item) : item;
    }

    /** The rows the last statement affected. 0 says that nothing was written, so it is not said of a write. */
    private @Nullable Integer write(JdbcClient jdbc, Map<String, @Nullable Object> values) {
        var before = 0;
        var affected = 0;
        for (var statement : sql.statements()) {
            before += affected;
            affected = bind(jdbc, statement, statement.text(), values).update();
        }

        if (returned != int.class) {
            return null;
        }

        if (affected == 0 && before > 0) {
            throw new IllegalStateException(method + " would return 0, but the statements before the last one wrote " + before
                    + ". Give each the WHERE of the last one. Only a @Transactional caller takes them back");
        }

        return affected;
    }

    private Pages<?> pages(JdbcClient jdbc, Sql.Statement select, Map<String, @Nullable Object> values) {
        // The line breaks end a comment the SQL may end with
        return new SlicedPages<>(
                method.getAnnotation(Pager.class).value(),
                () -> bind(jdbc, select, "SELECT COUNT(*) FROM (\n" + select.text() + "\n) AS paged", values).query(Integer.class).single(),
                (limit, offset) ->
                        bind(jdbc, select, select.text() + "\n LIMIT " + limit + " OFFSET " + offset, values).query(rows));
    }

    private static JdbcClient.StatementSpec bind(
            JdbcClient jdbc, Sql.Statement statement, String text, Map<String, @Nullable Object> values) {
        var bound = jdbc.sql(text);
        for (var name : statement.names()) {
            bound = bound.param(name, values.get(name));
        }

        return bound;
    }

    /** An int is what a single statement gives, and otherwise the rows that were affected. */
    private static boolean isRead(Method method, Sql sql) {
        return method.getReturnType() != void.class
                && (method.getReturnType() != int.class || sql.statements().size() == 1 && sql.statements().getFirst().givesRows());
    }

    private static boolean isContainer(Class<?> type) {
        return type == Optional.class || type == List.class || type == Pages.class;
    }

    private static Class<?> rowType(Method method) {
        var type = ResolvableType.forMethodReturnType(method);

        return (isContainer(method.getReturnType()) ? type.getGeneric(0) : type).toClass();
    }

    private static Class<?> rowType(Class<?> factory) {
        return ResolvableType.forClass(factory).as(RowFactory.class).getGeneric(0).toClass();
    }
}
