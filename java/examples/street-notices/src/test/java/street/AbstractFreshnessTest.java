package street;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.Method;
import bear.resource.ResourceClient;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import street.domain.NoticeInput;
import street.domain.NoticeWriter;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * tests/Story/CacheFreshnessTest.php of the PHP application: a write shows at once on every page the notice is or was
 * on, and leaves the pages of other shops kept. Each test reads the pages first, so an old copy would be kept.
 */
abstract class AbstractFreshnessTest extends AbstractStreetTest {
    private static final String NEW_TITLE = "年末年始の営業";
    private static final String NOTICES = "app://self/notices";
    private static final String FEED = "app://self/notice-feed";
    private static final String YEAR_END_NOTICE = "app://self/notice?noticeId=" + YEAR_END;

    @Autowired
    private ResourceClient client;

    @Autowired
    private NoticeWriter writer;

    private static String shop(int shopId) {
        return "app://self/shop?shopId=" + shopId;
    }

    private JsonNode get(String uri) {
        var response = client.get(uri);
        assertThat(response.code()).as(uri).isEqualTo(200);

        return JsonMapper.shared().valueToTree(response.content());
    }

    /** What a state is known by while it is kept: read again after a purge, it has another. */
    private String etag(String uri) {
        var etag = client.get(uri).resource().headers().get("ETag");
        assertThat(etag).as(uri).isNotNull();
        assertThat(client.get(uri).resource().headers()).as(uri + " is kept").containsEntry("ETag", etag);

        return etag;
    }

    private List<String> values(String uri, String name) {
        return get(uri).path("notices").valueStream().map(notice -> notice.path(name).asString()).toList();
    }

    private List<String> ids(String uri) {
        return values(uri, "noticeId");
    }

    private List<String> titles(String uri) {
        return values(uri, "title");
    }

    private void edit(Integer... shopIds) {
        var edited = client.request(Method.PUT, "app://self/notice-edit", AbstractRuleTest.edit(YEAR_END, NEW_TITLE, "本文", shopIds));
        assertThat(edited.code()).isEqualTo(303);
    }

    private String post(Integer... shopIds) {
        var posted = client.request(Method.POST, "app://self/office-notices", AbstractRuleTest.input(NEW_TITLE, "本文", shopIds));
        assertThat(posted.code()).isEqualTo(201);

        return JsonMapper.shared().valueToTree(posted.content()).path("noticeId").asString();
    }

    private void delete(String noticeId) {
        assertThat(client.request(Method.DELETE, "app://self/notice-delete", Map.of("noticeId", noticeId)).code()).isEqualTo(303);
    }

    @Test
    void movingANoticeToOtherShopsShowsOnTheShopsItLeftAndJoined() {
        // It is on shops 1, 2 and 3; shop 1 has a second page
        List.of(NOTICES, FEED, YEAR_END_NOTICE, shop(2)).forEach(this::etag);
        var leftSecondPage = etag(shop(1) + "&page=2");
        var left = etag(shop(3));
        var joined = etag(shop(5));
        var other = etag(shop(4));

        edit(2, 5);

        assertThat(etag(shop(4))).as("a shop the notice was never on").isEqualTo(other);
        assertThat(etag(shop(1) + "&page=2")).isNotEqualTo(leftSecondPage);
        assertThat(etag(shop(3))).isNotEqualTo(left);
        assertThat(etag(shop(5))).isNotEqualTo(joined);
        assertThat(titles(NOTICES).get(1)).isEqualTo(NEW_TITLE);
        assertThat(titles(FEED).get(1)).isEqualTo(NEW_TITLE);
        assertThat(get(YEAR_END_NOTICE).path("title").asString()).isEqualTo(NEW_TITLE);
        assertThat(get(YEAR_END_NOTICE).path("shops").valueStream().map(shop -> shop.path("shopId").asInt())).containsExactly(2, 5);
        assertThat(ids(shop(1) + "&page=2")).hasSize(2);
        assertThat(ids(shop(1))).doesNotContain(YEAR_END);
        assertThat(ids(shop(3))).doesNotContain(YEAR_END);
        assertThat(titles(shop(2))).contains(NEW_TITLE);
        assertThat(ids(shop(5))).contains(YEAR_END);
    }

    /** Not in PHP: a shop has to follow a notice it did not have when it was first read. */
    @Test
    void aShopFollowsANoticeThatJoinedIt() {
        etag(shop(5));
        edit(5);
        assertThat(ids(shop(5))).contains(YEAR_END);
        edit();
        assertThat(ids(shop(5))).doesNotContain(YEAR_END);
    }

    @Test
    void postingShowsOnTheListsAndTheShop() {
        var lastOfFirstPage = ids(NOTICES).get(19);
        List.of(NOTICES + "?page=2", FEED, shop(6)).forEach(this::etag);
        var other = etag(shop(4));

        post(6);

        assertThat(etag(shop(4))).isEqualTo(other);
        assertThat(titles(NOTICES).getFirst()).isEqualTo(NEW_TITLE);
        assertThat(ids(NOTICES + "?page=2").getFirst()).isEqualTo(lastOfFirstPage);
        assertThat(titles(FEED).getFirst()).isEqualTo(NEW_TITLE);
        assertThat(titles(shop(6))).containsExactly(NEW_TITLE);
    }

    @Test
    void deletingRemovesTheNoticeFromEveryPage() {
        List.of(NOTICES, FEED, YEAR_END_NOTICE, shop(3)).forEach(this::etag);
        var other = etag(shop(4));

        delete(YEAR_END);

        assertThat(etag(shop(4))).isEqualTo(other);
        assertThat(ids(NOTICES)).doesNotContain(YEAR_END);
        assertThat(ids(FEED)).doesNotContain(YEAR_END);
        assertThat(client.get(YEAR_END_NOTICE).code()).isEqualTo(404);
        assertThat(ids(shop(3))).doesNotContain(YEAR_END);
    }

    @Test
    void movingRefreshesTheFirstPageOfTheShopItLeftAndTheSecondPageOfTheList() {
        // It is first on shop 1; the first notice of the second page moves up when it leaves
        var firstOfSecondPage = ids(shop(1) + "&page=2").getFirst();
        var left = etag(shop(1));
        var secondPage = etag(NOTICES + "?page=2");
        var shops = etag("app://self/shops");

        edit(2, 5);

        assertThat(etag(shop(1))).isNotEqualTo(left);
        assertThat(etag(NOTICES + "?page=2")).isNotEqualTo(secondPage);
        assertThat(etag("app://self/shops")).as("a notice is not on the list of shops").isEqualTo(shops);
        assertThat(ids(shop(1))).doesNotContain(YEAR_END).contains(firstOfSecondPage);
    }

    @Test
    void postingRefreshesTheSecondPagesOfTheShopAndTheList() {
        var lastOfShop = ids(shop(1)).get(19);
        var lastOfList = ids(NOTICES).get(19);
        List.of(shop(1) + "&page=2", NOTICES + "?page=2").forEach(this::etag);
        var shops = etag("app://self/shops");

        post(1);

        assertThat(ids(shop(1) + "&page=2").getFirst()).isEqualTo(lastOfShop);
        assertThat(ids(NOTICES + "?page=2").getFirst()).isEqualTo(lastOfList);
        assertThat(etag("app://self/shops")).isEqualTo(shops);
    }

    @Test
    void deletingRefreshesTheSecondPagesOfTheShopAndTheList() {
        // It is on the first page of both; the first notice of each second page moves up
        var ofShop = ids(shop(1) + "&page=2");
        var ofList = ids(NOTICES + "?page=2");
        var shops = etag("app://self/shops");

        delete(YEAR_END);

        assertThat(ids(shop(1) + "&page=2")).isEqualTo(ofShop.subList(1, ofShop.size()));
        assertThat(ids(NOTICES + "?page=2").getFirst()).isEqualTo(ofList.get(1));
        assertThat(etag("app://self/shops")).isEqualTo(shops);
    }

    @Test
    void aNoticeForTheWholeStreetLeavesEveryShopKept() {
        var shop = etag(shop(1));
        List.of(NOTICES, FEED).forEach(this::etag);

        var noticeId = post();
        assertThat(titles(NOTICES).getFirst()).isEqualTo(NEW_TITLE);
        assertThat(titles(FEED).getFirst()).isEqualTo(NEW_TITLE);

        etag("app://self/notice?noticeId=" + noticeId);
        client.request(Method.PUT, "app://self/notice-edit", AbstractRuleTest.edit(noticeId, "冬の福引き", "本文"));
        assertThat(titles(NOTICES).getFirst()).isEqualTo("冬の福引き");
        assertThat(titles(FEED).getFirst()).isEqualTo("冬の福引き");
        assertThat(get("app://self/notice?noticeId=" + noticeId).path("title").asString()).isEqualTo("冬の福引き");

        delete(noticeId);
        assertThat(ids(NOTICES)).doesNotContain(noticeId);
        assertThat(ids(FEED)).doesNotContain(noticeId);
        assertThat(etag(shop(1))).isEqualTo(shop);
    }

    @Test
    void movingANoticeToTheWholeStreetRefreshesOnlyTheShopsItLeft() {
        var left = etag(shop(3));
        var other = etag(shop(4));

        edit();

        assertThat(etag(shop(4))).isEqualTo(other);
        assertThat(etag(shop(3))).isNotEqualTo(left);
        assertThat(ids(shop(3))).doesNotContain(YEAR_END);
    }

    /** The version in the query is one the page does not take: it is the same page. */
    @ParameterizedTest
    @ValueSource(strings = {"page://self/notice-feed", "page://self/notice-feed?v=1"})
    void editingRefreshesTheFeedPageTheHomepageRevalidates(String page) {
        var etag = etag(page);

        edit(1);

        assertThat(etag(page)).isNotEqualTo(etag);
        assertThat(titles(page).get(1)).isEqualTo(NEW_TITLE);
    }

    /** The writer commits without the resource, as when the application stops before the purge: the same request again catches up. */
    @Test
    void deletingAgainAfterAPurgeThatDidNotRunRefreshesTheShopsItWasOn() {
        var secondPage = ids(shop(1) + "&page=2");
        List.of(shop(1), shop(3)).forEach(this::etag);
        var other = etag(shop(4));
        writer.delete(YEAR_END);
        assertThat(ids(shop(3))).as("the old state is kept").contains(YEAR_END);

        delete(YEAR_END);

        assertThat(ids(shop(3))).doesNotContain(YEAR_END);
        assertThat(ids(shop(1))).doesNotContain(YEAR_END);
        assertThat(ids(shop(1) + "&page=2")).isEqualTo(secondPage.subList(1, secondPage.size()));
        assertThat(etag(shop(4))).isEqualTo(other);
    }

    @Test
    void editingAgainAfterAPurgeThatDidNotRunRefreshesTheShopsItLeft() {
        var firstOfSecondPage = ids(shop(1) + "&page=2").getFirst();
        List.of(shop(1), shop(3)).forEach(this::etag);
        var other = etag(shop(4));
        writer.update(YEAR_END, new NoticeInput(NEW_TITLE, "本文", List.of(2, 5)));

        edit(2, 5);

        assertThat(ids(shop(1))).doesNotContain(YEAR_END).contains(firstOfSecondPage);
        assertThat(ids(shop(3))).doesNotContain(YEAR_END);
        assertThat(titles(shop(2))).contains(NEW_TITLE);
        assertThat(ids(shop(5))).contains(YEAR_END);
        assertThat(etag(shop(4))).isEqualTo(other);
    }

    static List<Arguments> refusedWrites() {
        return List.of(
                Arguments.of(Method.POST, "app://self/office-notices", AbstractRuleTest.input(NEW_TITLE, "本文", 99), 400),
                Arguments.of(Method.PUT, "app://self/notice-edit", AbstractRuleTest.edit(YEAR_END, NEW_TITLE, "本文", 99), 400),
                Arguments.of(Method.PUT, "app://self/notice-edit", AbstractRuleTest.edit("no-such-notice", NEW_TITLE, "本文", 1), 404));
    }

    @ParameterizedTest
    @MethodSource("refusedWrites")
    void aRefusedWriteLeavesWhatIsKept(Method method, String uri, Map<String, Object> input, int code) {
        var kept = List.of(NOTICES, FEED, YEAR_END_NOTICE, shop(1));
        var before = kept.stream().map(this::etag).toList();

        assertThat(client.request(method, uri, input).code()).isEqualTo(code);

        assertThat(kept.stream().map(this::etag).toList()).isEqualTo(before);
    }
}
