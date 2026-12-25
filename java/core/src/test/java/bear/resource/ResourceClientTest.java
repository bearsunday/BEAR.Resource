package bear.resource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class ResourceClientTest {
    record Item(int id, @Nullable String color) {
    }

    @ResourceUri("app://self/item")
    static class ItemResource {
        @Link(rel = "next", href = "app://self/item{?id}")
        @Link(rel = "paint", href = "app://self/paint{?id}", method = Method.PUT)
        Resource<Item> onGet(int id, @Nullable String color) {
            return id > 9 ? Resource.notFound(Map.of("id", id)) : Resource.ok(new Item(id, color));
        }
    }

    @ResourceUri("app://self/paint")
    static class PaintResource {
        Resource<Void> onPut(int id, @Default("red") String color) {
            return Resource.seeOther("/item?id=" + id + "&color=" + color);
        }
    }

    @ResourceUri("app://self/door")
    static class DoorResource {
        @Link(rel = "next", href = "app://self/item{?id}")
        Resource<Item> onGet(String withheld) {
            return Resource.ok(new Item(1, null)).withhold(withheld);
        }
    }

    @ResourceUri("app://self/hall")
    static class HallResource {
        @Embed(rel = Embed.SELF, src = "app://self/door?withheld=next")
        Resource<Void> onGet() {
            return Resource.empty();
        }
    }

    @ResourceUri("app://self/broken")
    static class BrokenResource {
        @Link(rel = "typo", href = "app://self/itme{?id}")
        @Link(rel = "wrongMethod", href = "app://self/item{?id}", method = Method.DELETE)
        @Link(rel = "wrongParameter", href = "app://self/item{?itemId}")
        Resource<Item> onGet() {
            return Resource.ok(new Item(1, null));
        }
    }

    private final ResourceRegistry registry = new ResourceRegistry();

    ResourceClientTest() {
        registry.register(ItemResource.class, ItemResource::new);
        registry.register(PaintResource.class, PaintResource::new);
        registry.register(DoorResource.class, DoorResource::new);
        registry.register(HallResource.class, HallResource::new);
    }

    private ResourceClient client(ResourceClient.LinkPolicy policy) {
        ParameterConverter converter = (value, parameter) -> parameter.getType() == int.class ? (Object) Integer.valueOf(value) : value;

        var options = ResourceClient.Options.of(converter);

        return new ResourceClient(registry, policy == ResourceClient.LinkPolicy.SAFE ? options : options.declared(ResourceObserver.NONE));
    }

    private final ResourceClient user = client(ResourceClient.LinkPolicy.DECLARED);

    @Test
    void theBodyFillsTheHrefAndTheLinkQueryReplacesIt() {
        assertThat(user.get("app://self/item?id=1#link=self:next").content()).isEqualTo(new Item(1, null));
        assertThat(user.get("app://self/item?id=1#link=self:next?id=2&color=dark+blue").content()).isEqualTo(new Item(2, "dark blue"));
    }

    @Test
    void aWithheldLinkIsNotFollowed() {
        assertThat(user.get("app://self/door?withheld=next").resource().withheld()).containsExactly("next");
        assertThatThrownBy(() -> user.get("app://self/door?withheld=next#link=self:next"))
                .isInstanceOf(LinkException.class).hasMessageContaining("withholds rel:next");
        assertThat(user.get("app://self/hall").resource().withheld()).containsExactly("next");
    }

    @Test
    void onlyADeclaredLinkIsWithheld() {
        assertThatThrownBy(() -> user.get("app://self/door?withheld=nxet"))
                .isInstanceOfSatisfying(ResourceException.class, e -> assertThat(e.code()).isEqualTo(500));
    }

    @Test
    void aLinkIsFollowedWithItsMethodAndThenTheLocation() {
        var response = user.get("app://self/item?id=1#link=self:paint");

        assertThat(response.uri()).hasToString("app://self/item?id=1&color=red");
        assertThat(response.content()).isEqualTo(new Item(1, "red"));
    }

    @Test
    void anErrorStopsTheChain() {
        var response = user.get("app://self/item?id=1#link=self:next?id=10,self:next");

        assertThat(response.code()).isEqualTo(404);
        assertThat(response.content()).isEqualTo(Map.of("id", 10));
    }

    @Test
    void theClientOfAnApplicationDoesNotFollowAWrite() {
        assertThatThrownBy(() -> client(ResourceClient.LinkPolicy.SAFE).get("app://self/item?id=1#link=self:paint"))
                .isInstanceOf(LinkException.class)
                .hasMessageContaining("PUT");
    }

    @Test
    void aLinkThatIsNotDeclaredIsNotFollowed() {
        assertThatThrownBy(() -> user.get("app://self/item?id=1#link=self:erase"))
                .isInstanceOf(LinkException.class)
                .hasMessageContaining("[next, paint]");
    }

    @Test
    void aRequestThatDoesNotFitIsRefused() {
        assertThat(code("app://self/item")).isEqualTo(400);
        assertThat(code("app://self/item?id=x")).isEqualTo(400);
        assertThat(code("app://self/none")).isEqualTo(404);
        assertThat(code("app://self/paint?id=1")).isEqualTo(405);
    }

    @Test
    void brokenLinksAreFoundWithoutARequest() {
        registry.verifyLinks();
        registry.register(BrokenResource.class, BrokenResource::new);

        assertThatThrownBy(registry::verifyLinks)
                .hasMessageContaining("rel:typo -> GET app://self/itme{?id}: no such resource")
                .hasMessageContaining("rel:wrongMethod -> DELETE app://self/item{?id}: it does not take the method")
                .hasMessageContaining("rel:wrongParameter -> GET app://self/item{?itemId}: it has no parameter [itemId]");
    }

    private int code(String uri) {
        try {
            return user.get(uri).code();
        } catch (ResourceException e) {
            return e.code();
        }
    }
}
