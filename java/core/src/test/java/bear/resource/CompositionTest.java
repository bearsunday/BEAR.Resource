package bear.resource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/** What more than one resource makes together: embeds, trees and new links. */
class CompositionTest {
    /** Each request a resource answered, in order, and the thread it ran on. */
    private final List<String> requests = Collections.synchronizedList(new ArrayList<>());
    private final List<Thread> threads = Collections.synchronizedList(new ArrayList<>());

    private void requested(String request) {
        requests.add(request);
        threads.add(Thread.currentThread());
    }

    record Article(int id, int authorId) {
    }

    record Author(int authorId, String lang) {
    }

    record Filter(int id, @Default("de") String lang, @Nullable String note) {
        Filter {
            if (id < 0) {
                throw new IllegalArgumentException("id is below 0");
            }
        }
    }

    @ResourceUri("app://self/article")
    class ArticleResource {
        @Embed(rel = "author", src = "app://self/author{?authorId,lang}")
        @Embed(rel = "same", src = "app://self/author?authorId={id}")
        @Link(rel = "author", href = "app://self/author{?authorId}")
        Resource<Article> onGet(int id, @Default("ja") String lang) {
            requested("article " + id);

            return id > 9 ? Resource.notFound(Map.of("id", id)) : Resource.ok(new Article(id, id + 100));
        }

        Resource<Map<String, Integer>> onPost(int id) {
            return Resource.created("/author?authorId=" + id, Map.of("id", id));
        }
    }

    @ResourceUri("app://self/author")
    class AuthorResource {
        Resource<Author> onGet(int authorId, @Default("en") String lang) {
            requested("author " + authorId + " " + lang);

            return authorId == 109 ? Resource.refused(410, Map.of("gone", authorId)) : Resource.ok(new Author(authorId, lang));
        }
    }

    @ResourceUri("page://self/article")
    static class ArticlePage {
        @Embed(rel = Embed.SELF, src = "app://self/article{?id}")
        Resource<Void> onGet(int id) {
            return Resource.empty();
        }
    }

    @ResourceUri("app://self/filter")
    static class FilterResource {
        @Embed(rel = "author", src = "app://self/author?authorId={id}{&lang}")
        Resource<Filter> onGet(Filter filter) {
            return Resource.ok(filter);
        }
    }

    @ResourceUri("app://self/node")
    class NodeResource {
        @Link(rel = "next", href = "app://self/node?id={next}", crawl = "chain")
        @Link(rel = "leaf", href = "app://self/leaf?kind={kind}", crawl = "tree")
        Resource<List<Map<String, Object>>> onGet(@Default("1") int id) {
            requested("node " + id);

            return Resource.ok(List.of(
                    Map.of("id", id, "next", 3 - id, "kind", "a"),
                    Map.of("id", id + 10, "next", 3 - id, "kind", "a")));
        }
    }

    @ResourceUri("app://self/leaf")
    class LeafResource {
        Resource<Map<String, String>> onGet(String kind) {
            requested("leaf " + kind);

            return Resource.ok(Map.of("kind", kind));
        }
    }

    private ResourceClient client(Executor embeds) {
        return new ResourceClient(registry(), ResourceClient.Options.of(CONVERTER).withEmbeds(embeds));
    }

    private static final ParameterConverter CONVERTER =
            (value, type, parameter) -> type == int.class || type == Integer.class ? (Object) Integer.valueOf(value) : value;

    private ResourceRegistry registry() {
        var registry = new ResourceRegistry();
        registry.register(ArticleResource.class, ArticleResource::new);
        registry.register(AuthorResource.class, AuthorResource::new);
        registry.register(ArticlePage.class, ArticlePage::new);
        registry.register(FilterResource.class, FilterResource::new);
        registry.register(NodeResource.class, NodeResource::new);
        registry.register(LeafResource.class, LeafResource::new);

        return registry;
    }

    private final ResourceClient client = client(Runnable::run);

    @Test
    void anEmbedIsFilledWithTheBodyTheArgumentsAndTheirDefaults() {
        var response = client.get("app://self/article?id=1");

        assertThat(response.content()).isEqualTo(new Article(1, 101));
        assertThat(response.embedded().get("author").content()).isEqualTo(new Author(101, "ja"));
        assertThat(response.embedded().get("same").content()).isEqualTo(new Author(1, "en"));
        assertThat(client.get("app://self/article?id=1&lang=fr").embedded().get("author").content()).isEqualTo(new Author(101, "fr"));
    }

    @Test
    void embedsRunInOrderOnTheThreadOfTheCallerUnlessToldOtherwise() {
        client.get("app://self/article?id=1");

        assertThat(requests).containsExactly("article 1", "author 101 ja", "author 1 en");
        assertThat(threads).containsOnly(Thread.currentThread());
    }

    @Test
    void anExecutorRunsTheEmbedsAtOnce() {
        // Each embed waits for the other: one after another would never pass
        var both = new CyclicBarrier(2);
        try (var threads = Executors.newVirtualThreadPerTaskExecutor()) {
            var response = client(embed -> threads.execute(() -> {
                try {
                    both.await(10, TimeUnit.SECONDS);
                } catch (Exception e) {
                    return;
                }

                embed.run();
            })).get("app://self/article?id=1");

            assertThat(response.embedded()).containsOnlyKeys("author", "same");
            assertThat(both.isBroken()).isFalse();
        }
    }

    @Test
    void aRefusedRequestEmbedsNothing() {
        var response = client.get("app://self/article?id=10");

        assertThat(response.code()).isEqualTo(404);
        assertThat(response.embedded()).isEmpty();
        assertThat(requests).containsExactly("article 10");
    }

    @Test
    void anEmbedThatIsRefusedLeavesTheResourceAsItIs() {
        var response = client.get("app://self/article?id=9");

        assertThat(response.code()).isEqualTo(200);
        assertThat(response.embedded().get("author").code()).isEqualTo(410);
    }

    @Test
    void aSelfEmbedAnswersWithTheStateTheCodeAndTheEmbedsOfItsResource() {
        var found = client.get("page://self/article?id=1");
        assertThat(found.uri()).hasToString("page://self/article?id=1");
        assertThat(found.content()).isEqualTo(new Article(1, 101));
        assertThat(found.embedded()).containsOnlyKeys("author", "same");

        var missing = client.get("page://self/article?id=10");
        assertThat(missing.code()).isEqualTo(404);
        assertThat(missing.content()).isEqualTo(Map.of("id", 10));
    }

    @Test
    void aRecordTakesOneValueForEachComponent() {
        assertThat(client.get("app://self/filter?id=1").content()).isEqualTo(new Filter(1, "de", null));
        assertThat(client.request(Method.GET, "app://self/filter?id=1", Map.of("id", 2, "note", "x")).content()).isEqualTo(new Filter(2, "de", "x"));
    }

    @Test
    void theDefaultOfARecordFillsAnEmbedToo() {
        client.get("app://self/filter?id=1");

        assertThat(requests).containsExactly("author 1 de");
    }

    @Test
    void aRecordThatRefusesItsValuesIsABadRequest() {
        for (var uri : List.of("app://self/filter", "app://self/filter?id=x", "app://self/filter?id=-1")) {
            assertThatThrownBy(() -> client.get(uri)).as(uri)
                    .isInstanceOfSatisfying(ResourceException.class, e -> assertThat(e.code()).isEqualTo(400));
        }
    }

    @Test
    void aTreeGrowsInEachRowAndRequestsOneUriOnce() {
        var leaf = Map.of("kind", "a");

        assertThat(client.get("app://self/node#link=crawl:tree").content()).isEqualTo(List.of(
                Map.of("id", 1, "next", 2, "kind", "a", "leaf", leaf),
                Map.of("id", 11, "next", 2, "kind", "a", "leaf", leaf)));
        assertThat(requests).containsExactly("node 1", "leaf a");
    }

    @Test
    void aTreeThatLeadsBackToItselfEnds() {
        client.get("app://self/node?id=1#link=crawl:chain");

        assertThat(requests).containsExactly("node 1", "node 2", "node 1");
    }

    @Test
    void aNewLinkIsAddedUnderItsRel() {
        assertThat(client.get("app://self/article?id=1#link=new:author").content())
                .isEqualTo(Map.of("id", 1, "authorId", 101, "author", Map.of("authorId", 101, "lang", "en")));
    }

    @ResourceUri("app://self/door")
    static class DoorResource {
        private int knocks;

        record Door(String name) {
        }

        @Link(rel = "doKnock", href = "app://self/door", method = Method.POST)
        @Link(rel = "goCellar", href = "app://self/door{?key}")
        Resource<Door> onGet(@Nullable String key) {
            return key == null ? Resource.ok(new Door("front")) : Resource.refused(403, Map.of("message", "No"));
        }

        Resource<Void> onPost() {
            return ++knocks < 3 ? Resource.refused(401, Map.of("message", "Again")) : Resource.of(204, null);
        }
    }

    /** They read the refusal and are where they were, unlike with a part of the state that could not be read. */
    @Test
    void aUserWhoIsRefusedWhatTheyTryGoesOnFromWhereTheyAre() {
        var user = ResourceClient.of(new DoorResource()).followingWrites();

        var refused = user.get("app://self/door#link=new:doKnock,new:doKnock");
        assertThat(refused.code()).isEqualTo(200);
        assertThat(refused.content()).isEqualTo(Map.of("name", "front", "doKnock", Map.of("message", "Again")));
        assertThat(user.get("app://self/door#link=self:doKnock").code()).isEqualTo(204);
        assertThat(user.get("app://self/door#link=new:goCellar?key=1,self:doKnock").code()).isEqualTo(403);
    }

    @Test
    void aUserGoesToWhatWasMade() {
        var user = client.followingWrites();

        assertThat(client.request(Method.POST, "app://self/article?id=5").code()).isEqualTo(201);
        // A chain starts from the resource that was made, which has no link rel:author
        assertThatThrownBy(() -> user.request(Method.POST, "app://self/article?id=5#link=self:author"))
                .isInstanceOf(LinkException.class).hasMessageContaining("app://self/author?authorId=5");
    }

    @ResourceUri("app://self/broken")
    static class BrokenResource {
        @Embed(rel = "typo", src = "app://self/athor{?id}")
        @Embed(rel = "wrongParameter", src = "app://self/author?id={id}")
        @Embed(rel = "insideRecord", src = "app://self/filter{?id,note}")
        @Embed(rel = "needsMore", src = "app://self/author")
        @Link(rel = "write", href = "app://self/article{?id}", method = Method.POST, crawl = "tree")
        Resource<Void> onGet(int id) {
            return Resource.empty();
        }
    }

    @Test
    void aBrokenEmbedAndATreeThatWritesAreFoundBeforeTheFirstRequest() {
        registry().verifyLinks();

        var registry = registry();
        registry.register(BrokenResource.class, BrokenResource::new);
        assertThatThrownBy(registry::verifyLinks).isInstanceOf(LinkException.class)
                .hasMessageContaining("embed:typo").hasMessageContaining("embed:wrongParameter").hasMessageContaining("rel:write")
                .hasMessageContaining("embed:needsMore").hasMessageNotContaining("insideRecord");
    }

    @ResourceUri("app://self/articles")
    static class ArticlesResource {
        @Embed(rel = "author", src = "app://self/author{?authorId}")
        @Embed(rel = "best", src = "app://self/article{?id}")
        Resource<List<Article>> onGet(int id) {
            return Resource.ok(List.of(new Article(id, 1)));
        }
    }

    @Test
    void anEmbedThatNeedsAValueOfARowIsFoundBeforeTheFirstRequest() {
        var registry = registry();
        registry.register(ArticlesResource.class, ArticlesResource::new);

        assertThatThrownBy(registry::verifyLinks).isInstanceOf(LinkException.class)
                .hasMessageContaining("GET app://self/articles embed:author -> app://self/author{?authorId}")
                .hasMessageContaining("[authorId]").hasMessageContaining("@Link(crawl").hasMessageNotContaining("embed:best");
    }

    record Booking(String bookingId, int doctorId, String date, String time) {
    }

    @ResourceUri("app://self/slots")
    static class SlotsResource {
        Resource<Void> onGet(@Nullable Integer doctorId, @Nullable String date, @Default("1") int page) {
            return Resource.empty();
        }
    }

    @ResourceUri("page://self/slots")
    static class SlotsPage {
        @Embed(rel = Embed.SELF, src = "app://self/slots{?date}")
        Resource<Void> onGet(@Nullable Integer doctorId, @Nullable String date, @Default("1") int page) {
            return Resource.empty();
        }
    }

    @ResourceUri("app://self/bookings")
    static class BookingsResource {
        @Link(rel = "slots", href = "app://self/slots{?date}")
        @Link(rel = "again", href = "app://self/bookings{?date}", method = Method.POST)
        @Link(rel = "change", href = "app://self/booking{?bookingId}", method = Method.PUT)
        Resource<List<Booking>> onGet() {
            return Resource.ok(List.of());
        }

        Resource<Void> onPost(int doctorId, String date, String time) {
            return Resource.empty();
        }
    }

    @ResourceUri("app://self/booking")
    static class BookingResource {
        @Link(rel = "slots", href = "app://self/slots{?doctorId,date}")
        @Link(rel = "other", href = "app://self/booking")
        @Link(rel = "again", href = "app://self/bookings{?date}", method = Method.POST)
        Resource<Booking> onGet(@Nullable String bookingId) {
            return Resource.ok(new Booking("1", 1, "", ""));
        }

        Resource<Void> onPut(String bookingId, String time) {
            return Resource.empty();
        }
    }

    /** It can be meant, so it is told and nothing stops. */
    @Test
    void aLinkThatLeavesOutWhatIsThereIsTold() {
        var registry = new ResourceRegistry();
        registry.register(SlotsResource.class, SlotsResource::new);
        registry.register(SlotsPage.class, SlotsPage::new);
        registry.register(BookingsResource.class, BookingsResource::new);
        registry.register(BookingResource.class, BookingResource::new);
        registry.verifyLinks();

        assertThat(registry.doubtfulLinks()).containsExactly(
                "GET app://self/booking rel:again -> POST app://self/bookings{?date} leaves out [doctorId, time], which the body has",
                "GET app://self/bookings rel:slots -> GET app://self/slots{?date} leaves out [doctorId], which the body has",
                "GET page://self/slots embed:_self -> app://self/slots{?date} leaves out [doctorId], which the parameters or the body have");
    }

    @Test
    void aRequestDoesNotChooseWhatIsEmbedded() {
        assertThat(client.get("app://self/article?id=1&authorId=999").embedded().get("author").uri())
                .isEqualTo(client.get("app://self/article?id=1").embedded().get("author").uri());
    }

    @ResourceUri("app://self/hidden")
    static class PrivateResource {
        private Resource<Void> onGet() {
            return Resource.empty();
        }
    }

    @Test
    void aMethodAProxyCannotOverrideIsRefused() {
        assertThatThrownBy(() -> registry().register(PrivateResource.class, PrivateResource::new))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("must not be private");
    }

    @ResourceUri("app://self/ring")
    static class RingResource {
        @Embed(rel = "ring", src = "app://self/ring")
        Resource<Void> onGet() {
            return Resource.empty();
        }
    }

    @Test
    void aResourceThatEmbedsItselfIsFoundBeforeTheFirstRequest() {
        var registry = registry();
        registry.register(RingResource.class, RingResource::new);

        assertThatThrownBy(registry::verifyLinks).hasMessageContaining("app://self/ring embeds itself");
    }

    @ResourceUri("app://self/memo")
    static class MemoResource {
        @Embed(rel = "author", src = "app://self/author{?authorId}")
        @Embed(rel = "leaf", src = "app://self/leaf?kind=memo")
        Resource<Map<String, Object>> onGet(int id) {
            var memo = new HashMap<String, Object>(Map.of("id", id));
            memo.put("authorId", id == 1 ? null : id);

            return Resource.ok(memo);
        }
    }

    @ResourceUri("page://self/memo")
    static class MemoPage {
        @Embed(rel = Embed.SELF, src = "app://self/filter{?id}")
        Resource<Void> onGet(@Nullable Integer id) {
            return Resource.empty();
        }
    }

    @Test
    void anEmbedThatHasNothingToNameItIsNotRequested() {
        var registry = registry();
        registry.register(MemoResource.class, MemoResource::new);
        registry.register(MemoPage.class, MemoPage::new);
        registry.verifyLinks();
        var client = new ResourceClient(registry, ResourceClient.Options.of(CONVERTER));

        assertThat(client.get("app://self/memo?id=1").embedded()).containsOnlyKeys("leaf");
        assertThat(requests).containsExactly("leaf memo");
        assertThat(client.get("app://self/memo?id=2").embedded()).containsOnlyKeys("author", "leaf");
        // Without its self a page is nothing, and it is the request that did not say which
        assertThatThrownBy(() -> client.get("page://self/memo")).isInstanceOfSatisfying(ResourceException.class, e -> assertThat(e.code()).isEqualTo(400));
    }

    @ResourceUri("app://self/secret")
    static class SecretResource {
        Resource<Map<String, String>> onGet(@Default("no-store") String control) {
            return Resource.ok(Map.of("name", "x")).withHeader("Cache-Control", control).withHeader("X-App", "app").withHeader("X-Both", "app");
        }
    }

    @ResourceUri("page://self/secret")
    static class SecretPage {
        @Embed(rel = Embed.SELF, src = "app://self/secret{?control}")
        Resource<Void> onGet(@Nullable String control, String own) {
            return Resource.<Void>empty().withHeader("cache-control", own).withHeader("x-both", "page");
        }
    }

    @Test
    void theHeadersOfAPageAreLaidOverThoseOfItsSelf() {
        var registry = registry();
        registry.register(SecretResource.class, SecretResource::new);
        registry.register(SecretPage.class, SecretPage::new);
        var client = new ResourceClient(registry, ResourceClient.Options.of(CONVERTER));

        assertThat(client.get("page://self/secret?control=public&own=no-store").resource().headers())
                .containsEntry("Cache-Control", "no-store").containsEntry("X-App", "app").containsEntry("X-Both", "page").hasSize(3);
        assertThat(client.get("page://self/secret?control=public&own=no-cache").resource().headers()).containsEntry("Cache-Control", "no-cache");
        assertThat(client.get("page://self/secret?own=no-cache").resource().headers())
                .as("nobody takes back a no-store").containsEntry("Cache-Control", "no-store");
        assertThat(client.get("page://self/secret?control=private&own=public").resource().headers())
                .as("nor makes public what is private").containsEntry("Cache-Control", "no-store");
        assertThat(client.get("page://self/secret?control=private&own=private,no-cache").resource().headers())
                .as("a page that is private itself may be kept by its reader").containsEntry("Cache-Control", "private,no-cache");
    }

    @ResourceUri("page://self/twice")
    static class TwoStatesPage {
        @Embed(rel = Embed.SELF, src = "app://self/article{?id}")
        Resource<Article> onGet(int id) {
            return Resource.ok(new Article(id, id));
        }
    }

    @Test
    void aBodyTheSelfWouldReplaceIsFoundBeforeTheFirstRequest() {
        var registry = registry();
        registry.register(TwoStatesPage.class, TwoStatesPage::new);

        assertThatThrownBy(registry::verifyLinks).isInstanceOf(LinkException.class)
                .hasMessageContaining("page://self/twice embed:_self").hasMessageContaining("Resource<Void>");
    }
}
