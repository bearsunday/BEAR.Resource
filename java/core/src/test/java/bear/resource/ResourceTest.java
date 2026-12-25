package bear.resource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** What a resource can answer, and what a caller reads from it. */
class ResourceTest {
    record Item(int id) {
    }

    @ResourceUri("app://self/item")
    static class ItemResource {
        Resource<Item> onGet(int id) {
            return id > 9 ? Resource.notFound(Map.of("message", "none")) : Resource.ok(new Item(id));
        }

        Resource<Item> onPost(int id) {
            return Resource.created("/item?id=" + id, new Item(id));
        }

        Resource<Void> onPut(int id) {
            return Resource.seeOther("/item?id=" + id);
        }

        Resource<Void> onDelete(int id) {
            return id > 9 ? Resource.<Void>conflict(Map.of("id", id)).withHeader("Retry-After", "1") : Resource.of(204, null);
        }
    }

    private final ResourceClient client = ResourceClient.of(new ItemResource());

    private Response item(Method method, int id) {
        return client.request(method, "app://self/item", Map.of("id", id));
    }

    /** Whatever is in a value, it is one value of the request, as with a client. */
    @Test
    void theValuesOfALocationAreEncoded() {
        var values = new LinkedHashMap<String, Object>();
        values.put("id", "a&b=c 日本#%");
        values.put("tags", List.of("x", "y"));
        values.put("none", null);
        var seen = Resource.seeOther("/author?lang=ja", values);

        assertThat(seen.code()).isEqualTo(303);
        assertThat(seen.location()).isEqualTo("/author?lang=ja&id=a%26b%3Dc+%E6%97%A5%E6%9C%AC%23%25&tags=x&tags=y");
        assertThat(AppUri.parse("app://self" + seen.location()).query()).containsEntry("id", "a&b=c 日本#%").containsEntry("tags", List.of("x", "y"));

        var made = Resource.created("/author", Map.of("id", "日本"), Map.of("id", "日本"));
        assertThat(made.code()).isEqualTo(201);
        assertThat(made.location()).isEqualTo("/author?id=%E6%97%A5%E6%9C%AC");
        assertThat(made.body()).isEqualTo(Map.of("id", "日本"));
        assertThatThrownBy(() -> Resource.seeOther("//example.com/", Map.of())).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("//example.com/");
    }

    @Test
    void onlyAnErrorRefuses() {
        assertThatThrownBy(() -> Resource.refused(200, "x")).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("200");
        assertThatThrownBy(() -> Resource.of(404, "x")).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("refused(404");
        assertThatThrownBy(() -> Resource.of(303, null)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("seeOther");
        assertThatThrownBy(() -> Resource.of(204, "x")).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("no body");
        assertThat(Resource.of(202, "x").body()).isEqualTo("x");
    }

    @Test
    void aHeaderHasOneNameHoweverItIsWritten() {
        var resource = Resource.ok("x").withHeader("cache-control", "no-cache").withHeader("Cache-Control", "no-store").withHeader("location", "/a");

        assertThat(resource.headers()).hasSize(2).containsEntry("CACHE-CONTROL", "no-store");
        assertThat(resource.location()).isEqualTo("/a");
        assertThat(resource).isEqualTo(Resource.ok("x").withHeader("LOCATION", "/a").withHeader("Cache-Control", "no-store"));
        assertThat(Resource.ok("x").headers()).as("the first is as it was").isEmpty();
    }

    /** A cache may keep it as bytes. */
    @Test
    void itIsTheSameAfterItWasBytes() throws Exception {
        var resource = Resource.ok("x").withHeader("ETag", "1");
        var bytes = new ByteArrayOutputStream();
        new ObjectOutputStream(bytes).writeObject(resource);

        assertThat(new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray())).readObject()).isEqualTo(resource);
    }

    @Test
    void whatIsForwardedLeadsToTheLocationOrSaysTheSame() {
        assertThat(item(Method.POST, 1).forward()).isEqualTo(Resource.seeOther("/item?id=1"));
        assertThat(item(Method.PUT, 1).forward()).isEqualTo(Resource.seeOther("/item?id=1"));
        assertThat(item(Method.DELETE, 1).forward().code()).isEqualTo(204);
        assertThat(item(Method.GET, 1).forward().body()).isEqualTo(new Item(1));

        var refused = item(Method.DELETE, 10).forward();
        assertThat(refused.code()).isEqualTo(409);
        assertThat(refused.problem()).isEqualTo(Map.of("id", 10));
        assertThat(refused.headers()).containsEntry("Retry-After", "1");
    }

    @Test
    void aBodyIsReadAsItsType() {
        assertThat(item(Method.GET, 1).body(Item.class).id()).isEqualTo(1);
        assertThatThrownBy(() -> item(Method.GET, 10).body(Item.class)).isInstanceOf(ResourceException.class)
                .hasMessageContaining("app://self/item?id=10 answered 404").hasMessageContaining("Item");
        assertThatThrownBy(() -> item(Method.GET, 1).body(List.class)).isInstanceOf(ResourceException.class)
                .hasMessageContaining("Item, not a List");
        assertThatThrownBy(() -> item(Method.PUT, 1).body(Item.class)).isInstanceOf(ResourceException.class).hasMessageContaining("no body");
    }
}
