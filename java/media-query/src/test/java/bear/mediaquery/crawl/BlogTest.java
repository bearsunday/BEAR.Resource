package bear.mediaquery.crawl;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.LinkException;
import bear.resource.ResourceClient;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;

class BlogTest {
    /** The SQL that ran, in order. */
    private static final List<String> SQL = new ArrayList<>();

    @Import(Blog.class)
    static class Recorded {
        @Bean
        JdbcClient jdbcClient(JdbcTemplate jdbc) {
            var client = JdbcClient.create(jdbc);

            return (JdbcClient) Proxy.newProxyInstance(
                    getClass().getClassLoader(), new Class<?>[] {JdbcClient.class}, (proxy, method, arguments) -> {
                        SQL.add((String) arguments[0]);

                        return method.invoke(client, arguments);
                    });
        }
    }

    @Import(Blog.class)
    static class TwoLoaders {
        @Bean
        Blog.CommentLoader another(Blog.CommentQuery comments) {
            return new Blog.CommentLoader(comments);
        }
    }

    /** The package of the application, without the scan that finds the loader. */
    @EnableAutoConfiguration
    @AutoConfigurationPackage(basePackageClasses = Blog.class)
    static class NoLoader {
    }

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withPropertyValues("spring.datasource.url=jdbc:sqlite:target/blog.sqlite3");

    @Test
    void theCommentsOfEveryPostAreReadWithOneQuery() {
        runner.withUserConfiguration(Recorded.class).run(context -> {
            var jdbc = context.getBean(JdbcTemplate.class);
            jdbc.execute("DROP TABLE IF EXISTS comments");
            jdbc.execute("CREATE TABLE comments (id INTEGER, post_id INTEGER, body TEXT)");
            jdbc.execute("INSERT INTO comments VALUES (10, 1, 'a'), (30, 3, 'b'), (11, 1, 'c'), (40, 4, 'd')");
            var client = context.getBean(ResourceClient.class);

            SQL.clear();
            var plain = client.get("app://self/posts-without-loader#link=crawl:tree").content();
            assertThat(SQL).hasSize(3);

            SQL.clear();
            var tree = client.get("app://self/posts#link=crawl:tree").content();
            assertThat(SQL).singleElement().asString().contains("IN (:postIds)");
            assertThat(tree).isEqualTo(plain).isEqualTo(List.of(
                    Map.of("id", 1, "comments", List.of(
                            Map.of("id", 10, "postId", 1, "body", "a"), Map.of("id", 11, "postId", 1, "body", "c"))),
                    Map.of("id", 2, "comments", List.of()),
                    Map.of("id", 3, "comments", List.of(Map.of("id", 30, "postId", 3, "body", "b")))));
        });
    }

    @Test
    void aLinkThatCouldMeanTwoLoadersDoesNotStart() {
        runner.withUserConfiguration(TwoLoaders.class).run(context -> assertThat(context).getFailure()
                .rootCause().isInstanceOf(LinkException.class).hasMessageContaining("CommentLoader is the type of more than one bean"));
    }

    @Test
    void aLoaderThatIsNoBeanDoesNotStart() {
        runner.withUserConfiguration(NoLoader.class).run(context -> assertThat(context).getFailure()
                .rootCause().isInstanceOf(LinkException.class).hasMessageContaining("CommentLoader is registered"));
    }
}
