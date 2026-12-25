package bear.resource.spring.body;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.Resource;
import bear.resource.ResourceUri;
import jakarta.persistence.Entity;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** What an application is told of its resources as it starts. */
@ExtendWith(OutputCaptureExtension.class)
class BodyTypeTest {
    @Configuration
    @EnableAutoConfiguration
    static class Application {
    }

    @Entity
    static class Author {
    }

    record Article(String title, List<Author> authors) {
    }

    record Tree(String name, List<Tree> children) {
    }

    @Profile("entity")
    @ResourceUri("app://self/entity")
    static class EntityResource {
        Resource<Author> onGet() {
            return Resource.empty();
        }
    }

    @Profile("entities")
    @ResourceUri("app://self/entities")
    static class EntitiesResource {
        Resource<Map<String, List<Author>>> onGet() {
            return Resource.empty();
        }
    }

    @Profile("article")
    @ResourceUri("app://self/article")
    static class ArticleResource {
        Resource<Article> onGet() {
            return Resource.empty();
        }
    }

    @Profile("path")
    @ResourceUri("app://self/articles/{id}")
    static class PathResource {
        Resource<Void> onGet(int id) {
            return Resource.empty();
        }
    }

    interface Page<T> extends Iterable<T> {
        @Override
        Iterator<T> iterator();
    }

    @Profile("fine")
    @ResourceUri("app://self/page")
    static class PageResource {
        Resource<Page<String>> onGet() {
            return Resource.empty();
        }
    }

    @Profile("fine")
    @ResourceUri("app://self/fine")
    static class FineResource {
        Resource<Tree> onGet() {
            return Resource.empty();
        }

        Resource<Object> onPost() {
            return Resource.empty();
        }

        Resource<List<Map<String, Integer>>> onPut() {
            return Resource.empty();
        }

        Resource<String> onDelete() {
            return Resource.empty();
        }
    }

    private final WebApplicationContextRunner runner = new WebApplicationContextRunner().withUserConfiguration(Application.class);

    @Test
    void anEntityIsNoBody() {
        for (var resource : List.of(EntityResource.class, EntitiesResource.class, ArticleResource.class)) {
            runner.withPropertyValues("spring.profiles.active=" + resource.getAnnotation(Profile.class).value()[0]).run(context -> assertThat(context).getFailure().rootCause()
                    .hasMessageContaining("GET " + resource.getAnnotation(ResourceUri.class).value())
                    .hasMessageContaining("@Entity").hasMessageContaining(Author.class.getName()).hasMessageContaining("record"));
        }
    }

    @Test
    void aValueIsNoPartOfThePath() {
        runner.withPropertyValues("spring.profiles.active=path").run(context -> assertThat(context).getFailure().rootCause()
                .hasMessageContaining("app://self/articles/{id}").hasMessageContaining("app://self/article?id=1"));
    }

    @Test
    void aBodyWithoutNamesIsAWarning(CapturedOutput output) {
        runner.withPropertyValues("spring.profiles.active=fine").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(output).contains("GET app://self/page").contains("Page").doesNotContain("app://self/fine");
        });
    }
}
