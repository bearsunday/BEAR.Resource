package bear.resource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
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
    }

    private final ResourceClient client = new ResourceClient(registry, ResourceClient.Options.of(new JdkConverter()));
    private final ResourceClient user = client.followingWrites();

    @Test
    void theBodyFillsTheHrefAndTheLinkQueryReplacesIt() {
        assertThat(user.get("app://self/item?id=1#link=self:next").content()).isEqualTo(new Item(1, null));
        assertThat(user.get("app://self/item?id=1#link=self:next?id=2&color=dark+blue").content()).isEqualTo(new Item(2, "dark blue"));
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
        assertThatThrownBy(() -> client.get("app://self/item?id=1#link=self:paint"))
                .isInstanceOf(LinkException.class)
                .hasMessageContaining("PUT");
    }

    /** The observer of a story sees one request after another, whatever the application does with its embeds. */
    @Test
    void theOneThatWritesIsAnotherClientWithItsOwnObserver() {
        var seen = new ArrayList<String>();
        var story = client.followingWrites(new ResourceObserver() {
            @Override
            public Scope linkRequest(Method method, AppUri uri, List<LinkStep> links) {
                seen.add("link " + links);

                return ResourceObserver.NONE.linkRequest(method, uri, links);
            }

            @Override
            public Scope resourceRequest(Method method, AppUri uri) {
                seen.add(method + " " + uri.path());

                return ResourceObserver.NONE.resourceRequest(method, uri);
            }
        });

        assertThat(story.get("app://self/item?id=1#link=self:paint").code()).isEqualTo(200);
        assertThat(seen).containsExactly("link [self:paint]", "GET /item", "PUT /paint", "GET /item");
        assertThatThrownBy(() -> client.get("app://self/item?id=1#link=self:paint")).isInstanceOf(LinkException.class);
        user.get("app://self/item?id=1#link=self:paint");
        assertThat(seen).hasSize(4);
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
    }

    /** Who calls the client is the application itself, so its user must not be told that the fault is his. */
    @Test
    void aRequestForWhatIsNotThereIsAnErrorOfTheProgram() {
        assertThat(code("app://self/none")).isEqualTo(500);
        assertThat(code("app://self/paint?id=1")).isEqualTo(500);
        assertThat(code("self/item?id=1")).isEqualTo(500);
        assertThat(code("app://self/item?id=1#top")).isEqualTo(500);
        assertThat(code("app://self/item?id=1#link=next")).isEqualTo(500);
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
