package bear.resource.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.ResourceClient;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** Lists over HTTP, and names that are not the same in JSON. */
@SpringBootTest(properties = "bear.resource.http.app=/")
@AutoConfigureMockMvc
class ListTest {
    @Autowired
    private MockMvcTester http;

    @Autowired
    private ResourceClient client;

    private MvcTestResult post(String query, String json) {
        return http.post().uri("/tagged" + query).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    @ParameterizedTest
    @ValueSource(strings = {"tagIds=7&tagIds=2", "tagIds[]=7&tagIds[]=2", "tagIds[0]=7&tagIds[1]=2"})
    void aListIsTheSameInEachWayToWriteIt(String query) {
        assertThat(http.get().uri("/tagged?" + query)).hasStatusOk().bodyJson().extractingPath("$.tag_ids").isEqualTo(List.of(7, 2));
        assertThat(http.post().uri("/tagged").contentType(MediaType.APPLICATION_FORM_URLENCODED).content(query + "&text=a%2Cb"))
                .hasStatusOk().bodyJson().extractingPath("$.tag_ids").isEqualTo(List.of(7, 2));
    }

    @Test
    void aJsonArrayIsAListAndTakesThePlaceOfTheQuery() {
        assertThat(post("?tagIds[]=1", "{\"tagIds\": [7, 2], \"text\": \"a\"}")).hasStatusOk().bodyJson()
                .extractingPath("$.tag_ids").isEqualTo(List.of(7, 2));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "{\"text\": \"a\"}                              | tagIds   | required",
            "{\"tagIds\": [], \"text\": \"a\"}              | tag_ids  | minItems",
            "{\"tagIds\": [1, \"x\"], \"text\": \"a\"}      | tagIds.1 | type",
            "{\"tagIds\": [1, 0], \"text\": \"a\"}          | tag_ids.1 | minimum",
            "{\"tagIds\": [1], \"text\": [\"a\", \"b\"]}    | text     | type",
    })
    void whatDoesNotFitIsNamed(String json, String field, String type) {
        var answer = assertThat(post("", json)).hasStatus(400).bodyJson();

        answer.extractingPath("$.errors[0].field").isEqualTo(field);
        answer.extractingPath("$.errors[0].type").isEqualTo(type);
    }

    @Test
    void aNullInAListIsRefused() {
        assertThat(post("", "{\"tagIds\": [1, null], \"text\": \"a\"}")).hasStatus(400);
    }

    @Test
    void theLinksOfHalHaveTheList() {
        var links = assertThat(http.get().uri("/tagged?tagIds=7&tagIds=2")).bodyJson();

        links.extractingPath("$._links.self.href").isEqualTo("/tagged?tagIds=7&tagIds=2");
        links.extractingPath("$._links.again.href").isEqualTo("/tagged?tagIds=7&tagIds=2");
    }

    @Test
    void aTreeIsFilledByTheNamesOfJavaAndWhatIsNotThereIsNull() {
        var tree = client.get("app://self/tagged?tagIds=7&tagIds=9#link=crawl:tree").content();

        assertThat(tree).asString().isEqualTo("{tag_ids=[7, 9], text=, tags=[{tag_id=7, name={name=tag 7}}, {tag_id=9, name=null}]}");
    }

    /** After the tree has the names of JSON, a link is still filled by those of Java. */
    @Test
    void aLinkFollowsATree() {
        assertThat(client.get("app://self/tagged?tagIds=7#link=crawl:tree,self:again").code()).isEqualTo(200);
    }

    @Test
    void anotherRefusalIsTheAnswerInPlaceOfTheTree() {
        var refused = client.get("app://self/tags?tagIds=7#link=crawl:secret");

        assertThat(refused.code()).isEqualTo(403);
        assertThat(refused.content()).isEqualTo(Map.of("message", "secret"));
    }

    @Test
    void anEmbedThatWasRefusedIsNotInHal() {
        assertThat(http.get().uri("/named?tagId=7")).bodyJson().extractingPath("$._embedded.tagName.name").isEqualTo("tag 7");
        assertThat(http.get().uri("/named?tagId=9")).hasStatusOk().bodyJson().doesNotHavePath("$._embedded");
        assertThat(client.get("app://self/named?tagId=9").embedded().get("tagName").code()).isEqualTo(404);
    }
}
