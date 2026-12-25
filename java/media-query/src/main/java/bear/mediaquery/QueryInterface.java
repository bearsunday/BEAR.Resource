package bear.mediaquery;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.core.io.ResourceLoader;
import org.springframework.jdbc.core.simple.JdbcClient;

/** An interface with {@link DbQuery} methods and the SQL of each. */
final class QueryInterface {
    private final Class<?> type;
    private final Map<Method, Sql> sql = new HashMap<>();

    /** @param problems receives what does not fit, so that all of it is reported at once */
    QueryInterface(Class<?> type, String sqlDir, ResourceLoader resources, List<String> problems) {
        this.type = type;
        for (var method : type.getMethods()) {
            if (!Modifier.isAbstract(method.getModifiers())) {
                continue;
            }

            var name = type.getName() + '.' + method.getName() + "()";
            var query = method.getAnnotation(DbQuery.class);
            if (query == null) {
                problems.add(name + ": it has no @DbQuery");

                continue;
            }

            var location = sqlDir + query.value() + ".sql";
            try {
                var parsed = Sql.parse(resources.getResource("classpath:" + location).getContentAsString(StandardCharsets.UTF_8));
                Query.problems(method, parsed).forEach(problem -> problems.add(name + " " + location + ": " + problem));
                sql.put(method, parsed);
            } catch (FileNotFoundException e) {
                problems.add(name + ": no " + location);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    Class<?> type() {
        return type;
    }

    Object implement(AutowireCapableBeanFactory beans) {
        var jdbc = beans.getBean(JdbcClient.class);
        var queries = new HashMap<Method, Query>();
        sql.forEach((method, text) -> queries.put(method, new Query(method, text, factory(method, beans))));
        InvocationHandler handler = (proxy, method, arguments) -> {
            var query = queries.get(method);
            if (query != null) {
                return query.run(jdbc, arguments == null ? new Object[0] : arguments);
            }

            if (method.isDefault()) {
                return InvocationHandler.invokeDefault(proxy, method, arguments);
            }

            return switch (method.getName()) {
                case "equals" -> proxy == arguments[0];
                case "hashCode" -> System.identityHashCode(proxy);
                default -> type.getName() + " answered with SQL";
            };
        };

        return Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, handler);
    }

    @org.jspecify.annotations.Nullable
    private static RowFactory<?, ?> factory(Method method, AutowireCapableBeanFactory beans) {
        var factory = method.getAnnotation(DbQuery.class).factory();
        if (factory == RowFactory.class) {
            return null;
        }

        var bean = beans.getBeanProvider(factory).getIfAvailable();

        return bean != null
                ? bean
                : (RowFactory<?, ?>) beans.autowire(factory, AutowireCapableBeanFactory.AUTOWIRE_CONSTRUCTOR, false);
    }
}
