package bear.resource.openapi;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.openapi.shop.ShopApplication;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(classes = ShopApplication.class, properties = {"bear.resource.http.app=/", "spring.application.name=Shops", "spring.application.version=1.2"})
@AutoConfigureMockMvc
@Import(FitsOpenApi.class)
class OpenApiTest {
    @Autowired
    private MockMvcTester http;

    @Autowired
    private FitsOpenApi api;

    @Autowired
    private JsonMapper json;

    /** @param pointer where in the document, from the paths on or from the components on */
    private void assertAt(String pointer, String expected) {
        assertThat(at(pointer)).as(pointer).isEqualTo(json.readTree(expected));
    }

    private JsonNode at(String pointer) {
        return api.document().at(pointer);
    }

    @Test
    void theDocumentIsOpenApi() throws Exception {
        assertThat(http.get().uri("/openapi.json")).hasStatusOk().bodyJson().extractingPath("$.info.title").isEqualTo("Shops");
        assertThat(api.validateDocument()).isEmpty();
        assertThat(api.dangling()).isEmpty();
    }

    @Test
    void onlyTheResourcesHttpAnswersWithAreThere() {
        assertThat(at("/paths").propertyNames()).containsExactly("/first", "/order", "/photo", "/range", "/search", "/shop", "/shop/tags");
        assertThat(at("/paths/~1shop").propertyNames()).containsExactly("get", "post");
    }

    /** What the document says is required is refused when it is not sent, and nothing else is. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
        "{\"text\": \"a\", \"color\": \"red\"}                    | 201 | true",
        "{\"text\": \"a\", \"color\": \"red\", \"size\": null}    | 201 | true",
        "{\"text\": \"a\", \"color\": \"red\", \"kind\": \"alert\"} | 201 | true",
        "{\"text\": \"a\"}                                        | 400 | false",
        "{\"color\": \"red\"}                                     | 400 | false",
        "{\"text\": \"\", \"color\": \"red\"}                     | 400 | false",
    })
    void theBodyIsRequiredAsItIs(String body, int code, boolean valid) {
        assertThat(http.post().uri("/shop?shopId=1").contentType(MediaType.APPLICATION_JSON).content(body)).hasStatus(code);
        assertThat(api.validate("#/components/schemas/postShopInput", body).isEmpty()).isEqualTo(valid);
        assertThat(api.broken()).isEmpty();
    }

    @Test
    void theNamesOfALinkAreInTheQueryAndTheRestInTheBody() {
        assertAt("/paths/~1shop/post/parameters", """
                [{"name": "shopId", "in": "query", "required": true, "schema": {"type": "integer", "minimum": 1}}]""");
        assertAt("/components/schemas/postShopInput", """
                {"description": "A note about a shop.", "type": "object", "required": ["text", "color"], "properties": {
                  "text": {"type": "string", "minLength": 1},
                  "color": {"type": "string"},
                  "size": {"type": ["integer", "null"]},
                  "kind": {"enum": ["memo", "alert"], "default": "memo"}}}""");
    }

    @Test
    void withoutASchemaTheTypesTell() {
        assertAt("/paths/~1search/get/parameters", """
                [{"name": "phase", "in": "query", "schema": {"type": "string", "enum": ["in-progress", "OPEN"], "default": "in-progress"}},
                 {"name": "day", "in": "query", "schema": {"type": "string", "format": "date"}},
                 {"name": "size", "in": "query", "schema": {"type": "integer", "format": "int32", "default": 10}},
                 {"name": "kinds", "in": "query", "schema":
                  {"type": "array", "items": {"type": "string", "enum": ["memo", "alert"]}, "default": ["memo", "alert"]}}]""");
        assertThat(http.get().uri("/search?phase=OPEN&day=2026-01-31&kinds=memo")).hasStatusOk().bodyJson().extractingPath("$.text").isEqualTo("OPEN 2026-01-31 10 1");
        assertThat(http.get().uri("/search?phase=wip")).hasStatus(400);
        assertThat(api.broken()).isEmpty();
    }

    @Test
    void aListOfRecordsHasTheColumnsOfARow() {
        assertAt("/components/schemas/postOrderInput/properties/lines", """
                {"type": "array", "description": "A form sends the rows as lines[0][item].", "items": {
                  "type": "object", "required": ["item"], "properties": {
                    "item": {"type": "string"},
                    "count": {"type": "integer", "format": "int32", "default": 1},
                    "notes": {"type": "array", "items": {"type": "string"}}}}}""");
        assertThat(http.post().uri("/order").contentType(MediaType.APPLICATION_JSON).content("{\"lines\": [{\"item\": \"tea\"}]}")).hasStatusOk()
                .bodyJson().extractingPath("$.text").isEqualTo("1 1");
        assertThat(api.broken()).isEmpty();
    }

    @Test
    void aRuleAboutTheWholeInputIsNotSplit() {
        assertThat(at("/paths/~1range/put/parameters").isMissingNode()).isTrue();
        assertThat(at("/components/schemas/putRangeInput").has("anyOf")).isTrue();
        assertThat(at("/paths/~1range/get/description").asString()).contains("checked together, by the schema `range`");
        assertThat(at("/components/schemas/range").has("anyOf")).isTrue();
        assertThat(at("/paths/~1shop/get/responses/2XX/links/doMove").has("parameters")).isFalse();
        assertThat(http.get().uri("/range")).hasStatus(400);
        assertThat(http.put().uri("/range").contentType(MediaType.APPLICATION_FORM_URLENCODED).content("from=1")).hasStatus(303);
    }

    @Test
    void aLinkSaysWhatTheAnswerFillsAndWhatIsLeft() {
        assertAt("/paths/~1shop/get/responses/2XX/links", """
                {"goTags": {"operationId": "getShopTags", "parameters": {"shopId": "$response.body#/shopId"}},
                 "goNight": {"operationId": "getShopTags", "parameters": {"shopId": "9"}},
                 "goSearch": {"operationId": "getSearch", "description": "The client gives day."},
                 "doNote": {"operationId": "postShop", "parameters": {"shopId": "$response.body#/shopId"}},
                 "doMove": {"operationId": "putRange", "description": "The client gives from."}}""");
        assertThat(at("/paths/~1shop~1tags/get/description").asString()).isEqualTo("Followed as `goTags` from `/shop`.\n\nFollowed as `goNight` from `/shop`.");
    }

    /** Among them a schema that allows no other names, one that refers to another file, and a body that is a list. */
    @ParameterizedTest
    @CsvSource({"/shop?shopId=1, 200", "/shop?shopId=3, 404", "/shop?shopId=x, 400", "/shop, 400", "/first, 200", "/shop/tags?shopId=1, 200", "/photo, 200"})
    void theAnswerIsAsTheDocumentSays(String uri, int code) {
        assertThat(http.get().uri(uri)).hasStatus(code);
        assertThat(api.broken()).isEmpty();
    }

    @Test
    void anAnswerThatIsNotAsTheDocumentSaysIsFound() {
        var hal = "#/components/schemas/getShopHal";
        var shop = """
                {"shopId": 1, "name": "Cafe", "address": "1-2-3", "_embedded": {"tags": {"value": ["a"], "_links": {"self": {"href": "/"}}}},
                 "_links": {"self": {"href": "/"}, "doNote": {"href": "/", "method": "post"}}}""";

        assertThat(api.validate(hal, shop)).isEmpty();
        assertThat(api.validate(hal, shop.replace("1-2-3", "x"))).isNotEmpty();
        assertThat(api.validate(hal, shop.replace("Cafe", "Too long"))).isNotEmpty();
        assertThat(api.validate(hal, shop.replace("\"a\"", "1"))).isNotEmpty();
        assertThat(api.validate(hal, shop.replace("\"post\"", "\"put\""))).isNotEmpty();
        assertThat(api.validate(hal, shop.replace("\"shopId\": 1", "\"shopId\": 1, \"other\": 1"))).isNotEmpty();
        // The application refuses to answer with it too: address.json is read when it answers as well
        assertThat(http.get().uri("/shop?shopId=2")).hasFailed();
    }

    @Test
    void aFileIsSentAsAForm() {
        assertThat(at("/paths/~1photo/post/requestBody/content").propertyNames()).containsExactly("multipart/form-data");
        assertThat(http.post().multipart().uri("/photo").file(new MockMultipartFile("photo", "a.txt", "text/plain", new byte[] {1})).param("title", "a"))
                .hasStatus(303);
        assertThat(http.post().uri("/photo").param("title", "a")).hasStatus(409);
        assertThat(api.broken()).isEmpty();
    }
}
