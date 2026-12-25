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

    private final ResourceClient client = new ResourceClient(registry, ResourceClient.Options.of(new JdkConverter()));
    private final ResourceClient user = client.followingWrites();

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

    record Order(int id, String state) {
    }

    @ResourceUri("app://self/order")
    static class OrderResource {
        @Link(rel = "pay", href = "app://self/order{?id}", method = Method.PUT)
        @Link(rel = "again", href = "app://self/order{?id}")
        Resource<Order> onGet(int id) {
            return id > 9 ? Resource.notFound(Map.of("id", id))
                    : id == 1 ? Resource.ok(new Order(id, "open")) : Resource.ok(new Order(id, "paid")).withhold("pay").withHeader("X-Paid", "yes");
        }

        Resource<Map<String, Object>> onPut(int id, @Nullable String by) {
            return Resource.ok(Map.of("id", id, "by", String.valueOf(by)));
        }

        /** Its author misspelled the rel. */
        @Link(rel = "pay", href = "app://self/order{?id}")
        Resource<Void> onPost() {
            return Resource.<Void>empty().withhold("pya");
        }
    }

    @ResourceUri("page://self/order")
    static class OrderPage {
        @Link(rel = "print", href = "page://self/order{?id}")
        @Link(rel = "again", href = "page://self/order{?id}")
        @Embed(rel = Embed.SELF, src = "app://self/order{?id}")
        Resource<Void> onGet(int id) {
            return id == 1 ? Resource.empty() : Resource.<Void>empty().withhold("print");
        }
    }

    private ResourceClient orders() {
        return ResourceClient.of(new OrderResource(), new OrderPage());
    }

    private static List<String> rels(Response response) {
        return response.links().stream().map(Link::rel).toList();
    }

    @Test
    void aStateOffersTheLinksItDoesNotWithhold() {
        assertThat(rels(orders().get("app://self/order?id=1"))).containsExactly("pay", "again");
        assertThat(rels(orders().get("app://self/order?id=2"))).containsExactly("again");
        assertThat(rels(orders().get("app://self/order?id=10"))).as("a refusal leads nowhere").isEmpty();
        assertThatThrownBy(() -> orders().followingWrites().get("app://self/order?id=2#link=self:pay"))
                .isInstanceOf(LinkException.class).hasMessageContaining("withholds rel:pay");
    }

    @Test
    void aPageOffersTheLinksOfItsSelfToo() {
        var page = orders().get("page://self/order?id=1");

        assertThat(rels(page)).containsExactly("print", "again", "pay");
        assertThat(page.links().get(1).href()).as("its own before the other").startsWith("page:");
        assertThat(rels(orders().get("page://self/order?id=2"))).containsExactly("again");
    }

    @Test
    void onlyADeclaredLinkCanBeWithheld() {
        assertThatThrownBy(() -> orders().request(Method.POST, "app://self/order"))
                .isInstanceOf(LinkException.class).hasMessageContaining("withholds rel:pya").hasMessageContaining("[pay]");
    }

    /** The page that forwards it has links of its own. */
    @Test
    void aForwardedStateLeavesBehindWhatItWithheld() {
        assertThat(orders().get("app://self/order?id=2").forward())
                .isEqualTo(Resource.ok(new Order(2, "paid")).withHeader("X-Paid", "yes"));
    }

    /** What is written in the program may write; what comes in a URI may not. */
    @Test
    void aProgramFollowsALinkOfAResponseByItsName() {
        var client = orders();
        var page = client.get("page://self/order?id=1");

        assertThat(client.follow(page, "pay", Map.of("by", "card")).content()).isEqualTo(Map.of("id", 1, "by", "card"));
        assertThat(client.follow(page, "again").uri()).hasToString("page://self/order?id=1");
        assertThatThrownBy(() -> client.follow(client.get("app://self/order?id=2"), "pay"))
                .isInstanceOf(LinkException.class).hasMessageContaining("withholds");
        assertThatThrownBy(() -> client.follow(page, "erase")).isInstanceOf(LinkException.class).hasMessageContaining("[print, again, pay]");
        assertThatThrownBy(() -> client.get("page://self/order?id=1#link=self:pay")).isInstanceOf(LinkException.class).hasMessageContaining("PUT");
    }
}
