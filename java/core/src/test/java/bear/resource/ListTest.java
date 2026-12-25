package bear.resource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Parameters with more than one value. */
class ListTest {
    record Search(@Nullable List<String> tags, @Default({}) List<Integer> ids, @Default({"b", "a"}) List<String> order, @Nullable String word) {
    }

    @ResourceUri("app://self/search")
    static class SearchResource {
        @Link(rel = "same", href = "app://self/search{?tags*,ids*,order*}")
        @Link(rel = "one", href = "app://self/search?tags={word}")
        @Link(rel = "byTag", href = "app://self/search{?word,tags*}")
        @Embed(rel = "echo", src = "app://self/echo{?tags*}")
        Resource<Search> onGet(Search search) {
            return Resource.ok(search);
        }
    }

    @ResourceUri("app://self/echo")
    static class EchoResource {
        Resource<List<String>> onGet(@Default({"none"}) List<String> tags) {
            return Resource.ok(tags);
        }
    }

    private static ResourceRegistry registry() {
        var registry = new ResourceRegistry();
        registry.register(SearchResource.class, SearchResource::new);
        registry.register(EchoResource.class, EchoResource::new);

        return registry;
    }

    private final ResourceClient client = new ResourceClient(registry(), ResourceClient.Options.of(new JdkConverter()));

    private Search search(String uri) {
        return (Search) client.get(uri).content();
    }

    @ParameterizedTest
    @CsvSource({
            "tags=a&tags=b%2Cc", "tags[]=a&tags[]=b%2Cc", "tags%5B0%5D=a&tags%5B1%5D=b%2Cc", "tags=a&tags[]=b%2Cc"})
    void theWaysToWriteAListAreTheSame(String query) {
        assertThat(search("app://self/search?" + query).tags()).containsExactly("a", "b,c");
        assertThat(search("app://self/search#link=self:same?" + query).tags()).containsExactly("a", "b,c");
        assertThat(AppUri.parse("app://self/search?" + query)).hasToString("app://self/search?tags=a&tags=b%2Cc");
    }

    @Test
    void whatIsChosenTakesThePlaceOfTheStateInTheLink() {
        var chosen = client.get("app://self/search?tags=a&tags=b#link=self:byTag?tags=c&word=x&ids=1");

        assertThat(chosen.uri()).hasToString("app://self/search?word=x&tags=c&ids=1");
    }

    @Test
    void anEmptyListIsNotTheSameAsNone() {
        assertThat(search("app://self/search")).isEqualTo(new Search(null, List.of(), List.of("b", "a"), null));

        var empty = client.request(Method.GET, "app://self/search?tags=a&order=x", Map.of("tags", List.of(), "order", List.of()));
        assertThat(empty.content()).isEqualTo(new Search(List.of(), List.of(), List.of(), null));
        assertThat(empty.embedded().get("echo").content()).isEqualTo(List.of());
        assertThat(client.get("app://self/search").embedded().get("echo").content()).isEqualTo(List.of("none"));
    }

    @Test
    void aLinkExpandsTheListOfTheBody() {
        assertThat(search("app://self/search?tags=a&ids=1&ids=2#link=self:same")).isEqualTo(new Search(List.of("a"), List.of(1, 2), List.of("b", "a"), null));
        assertThat(search("app://self/search?word=w#link=self:one").tags()).containsExactly("w");
    }

    @Test
    void whatDoesNotFitIsRefusedWithItsPlace() {
        assertThatThrownBy(() -> client.get("app://self/search?ids=1&ids=x&word=a&word=b")).isInstanceOfSatisfying(ResourceException.class, e -> {
            assertThat(e.code()).isEqualTo(400);
            assertThat(e.errors()).containsExactly(
                    new InputError("ids.1", "type", "The parameter ids.1 is not a Integer"),
                    new InputError("word", "type", "The parameter word takes one value, not a list"));
        });
        assertThatThrownBy(() -> client.get("app://self/search?word[]=a")).isInstanceOf(ResourceException.class);
    }

    @ResourceUri("app://self/broken")
    static class Broken {
        record Body(List<String> tags, String word) {
        }

        @Link(rel = "noStar", href = "app://self/echo{?tags}")
        @Link(rel = "star", href = "app://self/search{?word*}")
        @Link(rel = "listForOne", href = "app://self/search?word={tags}")
        Resource<Body> onGet() {
            return Resource.empty();
        }
    }

    @Test
    void aLinkThatDoesNotFitAListIsFoundBeforeTheFirstRequest() {
        var registry = registry();
        registry.verifyLinks();
        registry.register(Broken.class, Broken::new);

        assertThatThrownBy(registry::verifyLinks)
                .hasMessageContaining("rel:noStar -> GET app://self/echo{?tags}: its parameter tags is a list: {?tags*}")
                .hasMessageContaining("rel:star -> GET app://self/search{?word*}: its parameter word takes one value")
                .hasMessageContaining("rel:listForOne -> GET app://self/search?word={tags}: [tags] is a list");
    }

    @ResourceUri("app://self/set")
    static class SetResource {
        Resource<Void> onGet(Set<String> tags) {
            return Resource.empty();
        }
    }

    @ResourceUri("app://self/default")
    static class DefaultResource {
        Resource<Void> onGet(@Default({}) String word) {
            return Resource.empty();
        }
    }

    @Test
    void aParameterNoRequestCouldFillIsRefusedAtOnce() {
        assertThatThrownBy(() -> registry().register(SetResource.class, SetResource::new)).hasMessageContaining("several values are a List");
        assertThatThrownBy(() -> registry().register(DefaultResource.class, DefaultResource::new)).hasMessageContaining("its @Default has 0");
    }

    enum Status {
        OPEN
    }

    record Filter(@Nullable LocalDate from, @Default("1") int page, @Nullable Status status, @Default({}) List<Integer> ids,
            @Nullable String word, @Nullable List<String> tags) {
    }

    @ResourceUri("app://self/filter")
    static class FilterResource {
        @Embed(rel = "page", src = "app://self/number?n={page}")
        @Embed(rel = "from", src = "app://self/number?n={from}")
        Resource<Filter> onGet(Filter filter) {
            return Resource.ok(filter);
        }
    }

    @ResourceUri("app://self/number")
    static class NumberResource {
        Resource<String> onGet(Object n) {
            return Resource.ok("n" + n);
        }

        Resource<Integer> onPut(int n) {
            return Resource.ok(n);
        }
    }

    /** A form sends the fields its user left empty, too. */
    @Test
    void anEmptyTextIsNothingWhereATextIsNotTaken() {
        var registry = new ResourceRegistry();
        registry.register(FilterResource.class, FilterResource::new);
        registry.register(NumberResource.class, NumberResource::new);
        registry.verifyLinks();
        var client = new ResourceClient(registry, ResourceClient.Options.of((value, type, parameter) ->
                type == Object.class ? value : new JdkConverter().convert(value, type, parameter)));

        var empty = client.get("app://self/filter?from=&page=&status=&ids=&word=&tags=");
        assertThat(empty.content()).isEqualTo(new Filter(null, 1, null, List.of(), "", List.of("")));
        assertThat(empty.embedded()).as("the default, and nothing").containsOnlyKeys("page");
        assertThat(empty.embedded().get("page").content()).isEqualTo("n1");
        assertThat(((Filter) client.get("app://self/filter?ids=&ids=2&ids=").content()).ids()).containsExactly(2);
        assertThatThrownBy(() -> client.request(Method.PUT, "app://self/number?n=")).isInstanceOfSatisfying(ResourceException.class, e -> {
            assertThat(e.code()).isEqualTo(400);
            assertThat(e.errors()).extracting(InputError::type).containsExactly("required");
        });
    }
}
