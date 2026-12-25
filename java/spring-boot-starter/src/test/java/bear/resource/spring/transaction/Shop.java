package bear.resource.spring.transaction;

import bear.resource.JsonSchema;
import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Resources that write a row and then answer with the code they are asked for. */
@SpringBootApplication
@EnableTransactionManagement
class Shop {
    @Bean
    DataSource dataSource() {
        return new EmbeddedDatabaseBuilder().setType(EmbeddedDatabaseType.H2).generateUniqueName(true).build();
    }

    @Bean
    PlatformTransactionManager transactionManager(DataSource source) {
        return new JdbcTransactionManager(source);
    }

    @Bean
    JdbcTemplate jdbc(DataSource source) {
        var jdbc = new JdbcTemplate(source);
        jdbc.execute("CREATE TABLE written (name VARCHAR(100))");

        return jdbc;
    }

    /** Writes and answers. */
    abstract static class Writing {
        private final JdbcTemplate jdbc;

        Writing(JdbcTemplate jdbc) {
            this.jdbc = jdbc;
        }

        Resource<Void> write(int code) {
            jdbc.update("INSERT INTO written VALUES (?)", getClass().getSimpleName().replaceFirst("\\$.*", ""));

            return code >= 400 ? Resource.refused(code, Map.of("message", "refused")) : Resource.seeOther("/written");
        }
    }

    @ResourceUri("app://self/on-method")
    static class OnMethod extends Writing {
        OnMethod(JdbcTemplate jdbc) {
            super(jdbc);
        }

        @Transactional
        Resource<Void> onPut(int code) {
            return write(code);
        }

        @Transactional
        Resource<Void> onGet(int code) {
            return write(code);
        }
    }

    @Transactional
    @ResourceUri("app://self/on-class")
    static class OnClass extends Writing {
        OnClass(JdbcTemplate jdbc) {
            super(jdbc);
        }

        Resource<Void> onPost(int code) {
            return write(code);
        }
    }

    @ResourceUri("app://self/without")
    static class Without extends Writing {
        Without(JdbcTemplate jdbc) {
            super(jdbc);
        }

        Resource<Void> onPut(int code) {
            return write(code);
        }
    }

    @ResourceUri("app://self/apart")
    static class Apart extends Writing {
        Apart(JdbcTemplate jdbc) {
            super(jdbc);
        }

        @Transactional(propagation = Propagation.REQUIRES_NEW)
        Resource<Void> onPut(int code) {
            return write(code);
        }
    }

    @ResourceUri("app://self/nested")
    static class Nested extends Writing {
        Nested(JdbcTemplate jdbc) {
            super(jdbc);
        }

        @Transactional(propagation = Propagation.NESTED)
        Resource<Void> onPut(int code) {
            return write(code);
        }
    }

    /** Writes, requests another resource that refuses, and goes on or gives its answer. */
    @ResourceUri("app://self/outer")
    static class Outer extends Writing {
        private final ResourceClient client;

        Outer(JdbcTemplate jdbc, ResourceClient client) {
            super(jdbc);
            this.client = client;
        }

        @Transactional
        Resource<Object> onPut(Method method, String inner, boolean goOn) {
            write(303);
            var answer = client.request(method, inner);

            return goOn ? Resource.seeOther("/written") : answer.forward();
        }
    }

    /** Refuses, and has another resource write that it did. */
    @ResourceUri("app://self/failing")
    static class Failing extends Writing {
        private final ResourceClient client;

        Failing(JdbcTemplate jdbc, ResourceClient client) {
            super(jdbc);
            this.client = client;
        }

        @Transactional
        Resource<Void> onPut() {
            write(303);
            client.request(Method.PUT, "app://self/apart?code=303");

            return Resource.refused(403, Map.of("message", "refused"));
        }
    }

    /** Answers with a body its schema does not allow. */
    @ResourceUri("app://self/misfit")
    static class Misfit extends Writing {
        Misfit(JdbcTemplate jdbc) {
            super(jdbc);
        }

        @Transactional
        @JsonSchema("event.json")
        Resource<Map<String, Object>> onPut() {
            write(303);

            return Resource.ok(Map.of());
        }
    }

    /** A bean and a resource that need each other. */
    @Profile("circle")
    @ResourceUri("app://self/circle")
    static class Circle extends Writing {
        @Autowired
        private CircleBean bean;

        Circle(JdbcTemplate jdbc) {
            super(jdbc);
        }

        @Transactional
        Resource<Void> onPut(int code) {
            return write(code);
        }
    }

    @Profile("circle")
    @Component
    static class CircleBean {
        @Autowired
        private Circle resource;
    }

    static List<String> written(JdbcTemplate jdbc) {
        return jdbc.queryForList("SELECT name FROM written ORDER BY name", String.class);
    }
}
