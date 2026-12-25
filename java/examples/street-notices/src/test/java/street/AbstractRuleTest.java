package street;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bear.resource.Method;
import bear.resource.ResourceClient;
import bear.resource.ResourceException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import street.web.ListParameters;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** tests/Rule of the PHP application: the rules of stories.md that a story cannot carry. */
abstract class AbstractRuleTest extends AbstractStreetTest {
    @Autowired
    ResourceClient client;

    static List<Arguments> refusedInputs() {
        return List.of(
                Arguments.of("", "本文"),
                Arguments.of("　 ", "本文"),
                Arguments.of("題".repeat(51), "本文"),
                Arguments.of("題名", ""),
                Arguments.of("題名", "\n\n"),
                Arguments.of("題名", "本".repeat(1001)));
    }

    static Map<String, Object> input(String title, String body, Integer... shopIds) {
        var input = new LinkedHashMap<String, Object>(ListParameters.of("shopIds", List.of(shopIds)));
        input.put("title", title);
        input.put("body", body);

        return input;
    }

    static Map<String, Object> edit(String noticeId, String title, String body, Integer... shopIds) {
        var input = input(title, body, shopIds);
        input.put("noticeId", noticeId);

        return input;
    }

    JsonNode officeNotice(String noticeId) {
        return JsonMapper.shared().valueToTree(client.get("app://self/office-notice?noticeId=" + noticeId).content());
    }

    private void assertBadRequest(Method method, String uri, Map<String, Object> input) {
        assertThatThrownBy(() -> client.request(method, uri, input))
                .isInstanceOfSatisfying(ResourceException.class, e -> assertThat(e.code()).isEqualTo(400));
    }

    @ParameterizedTest
    @MethodSource("refusedInputs")
    void postingNeedsTitleAndBodyWithinTheirLengths(String title, String body) {
        assertBadRequest(Method.POST, "app://self/office-notices", input(title, body));
    }

    @ParameterizedTest
    @MethodSource("refusedInputs")
    void editingKeepsTheRulesOfPosting(String title, String body) {
        assertBadRequest(Method.PUT, "app://self/notice-edit", edit(YEAR_END, title, body));
    }

    @Test
    void aTitleOf50AndABodyOf1000CharactersArePosted() {
        assertThat(client.request(Method.POST, "app://self/office-notices", input("題".repeat(50), "本".repeat(1000))).code()).isEqualTo(201);
        assertThat(client.request(Method.POST, "app://self/office-notices", input("😀".repeat(50), "本文")).code()).isEqualTo(201);
    }

    @Test
    void aShopSentTwiceIsLinkedOnce() {
        var edited = client.request(Method.PUT, "app://self/notice-edit", edit(YEAR_END, "題名", "本文", 7, 2, 7));

        assertThat(edited.code()).isEqualTo(303);
        assertThat(officeNotice(YEAR_END).path("shopIds").toString()).isEqualTo("[2,7]");
    }

    @Test
    void aNoticeThatIsGoneCannotBeEdited() {
        assertThat(client.request(Method.PUT, "app://self/notice-edit", edit("no-such-notice", "題名", "本文")).code()).isEqualTo(404);
    }

    @Test
    void editingWithAShopThatDoesNotExistIsRefusedAndChangesNothing() {
        var refused = client.request(Method.PUT, "app://self/notice-edit", edit(YEAR_END, "題名", "本文", 1, 99));

        assertThat(refused.code()).isEqualTo(400);
        assertThat(officeNotice(YEAR_END).path("shopIds").toString()).isEqualTo("[1,2,3]");
        assertThat(officeNotice(YEAR_END).path("title").asString()).isEqualTo("年末年始のお休み");
    }

    @Test
    void deletingADeletedNoticeAgainAnswersTheSame() {
        for (var time = 1; time <= 2; time++) {
            var deleted = client.request(Method.DELETE, "app://self/notice-delete", Map.of("noticeId", YEAR_END));
            assertThat(deleted.code()).isEqualTo(303);
            assertThat(deleted.resource().location()).isEqualTo("/office-notices");
        }

        assertThat(client.get("app://self/notice?noticeId=" + YEAR_END).code()).isEqualTo(404);
    }
}
