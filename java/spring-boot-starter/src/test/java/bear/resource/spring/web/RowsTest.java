package bear.resource.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.Default;
import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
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

/** Rows over HTTP, and the sentences a schema has for what does not fit. */
@SpringBootTest(properties = "bear.resource.http.app=/")
@AutoConfigureMockMvc
class RowsTest {
    record Guest(String name, @Nullable Integer age, @Default({}) List<String> allergies) {
    }

    record Party(@Default({}) List<Guest> guests, @Nullable String place) {
    }

    @ResourceUri("app://self/party")
    static class PartyResource {
        @Link(rel = "again", href = "app://self/party{?guests*}")
        @Link(rel = "invite", href = "app://self/party{?guests*,place}", method = Method.POST)
        Resource<Party> onGet(@Default({}) List<Guest> guests) {
            return Resource.ok(new Party(guests, null));
        }

        @JsonSchema(params = "party.json")
        Resource<Party> onPost(Party party) {
            return Resource.ok(party);
        }
    }

    private static final List<?> GUESTS = List.of(
            Map.of("name", "Ann", "age", 7, "allergies", List.of("egg", "nut")), Map.of("name", "Bob", "allergies", List.of()));

    @Autowired
    private MockMvcTester http;

    private MvcTestResult post(String json) {
        return http.post().uri("/party").contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    @Test
    void aFormAndJsonGiveTheSameRows() {
        var form = "place=hall&guests[0][name]=Ann&guests[0][age]=7&guests[0][allergies][]=egg&guests[0][allergies][]=nut&guests[1][name]=Bob";
        assertThat(http.post().uri("/party").contentType(MediaType.APPLICATION_FORM_URLENCODED).content(form)).hasStatusOk().bodyJson()
                .convertTo(Party.class).isEqualTo(new Party(List.of(new Guest("Ann", 7, List.of("egg", "nut")), new Guest("Bob", null, List.of())), "hall"));
        assertThat(post("{\"place\": \"hall\", \"guests\": [{\"name\": \"Ann\", \"age\": 7, \"allergies\": [\"egg\", \"nut\"]}, {\"name\": \"Bob\", \"age\": null}]}"))
                .hasStatusOk().bodyJson()
                .convertTo(Party.class).isEqualTo(new Party(List.of(new Guest("Ann", 7, List.of("egg", "nut")), new Guest("Bob", null, List.of())), "hall"));
    }

    /** The names are read before the resource is asked, also those it does not take. */
    @ParameterizedTest
    @ValueSource(strings = {"[]", "[0][a]"})
    void aNameThatWouldKeepAProcessorBusyIsRefused(String part) {
        var name = "other" + part.repeat(24_000 / part.length());

        assertThat(http.post().uri("/party").contentType(MediaType.APPLICATION_FORM_URLENCODED).content(name + "=1")).hasStatus(400);
        assertThat(post("{\"" + name + "\": 1}")).hasStatus(400);
        assertThat(post("{\"guests\": " + "[{\"guests\": ".repeat(200) + "1" + "}]".repeat(200) + "}")).hasStatus(400);
    }

    /** The names of a form of Spring MVC, {@code th:field="*{guests[0].name}"}. */
    @Test
    void aFormAndJsonMayNameAColumnWithADot() {
        var party = new Party(List.of(new Guest("Ann", 7, List.of("egg"))), "hall");
        var form = "place=hall&guests[0].name=Ann&guests[0].age=7&guests[0].allergies=egg";

        assertThat(http.post().uri("/party").contentType(MediaType.APPLICATION_FORM_URLENCODED).content(form)).hasStatusOk().bodyJson()
                .convertTo(Party.class).isEqualTo(party);
        assertThat(post("{\"place\": \"hall\", \"guests[0].name\": \"Ann\", \"guests[0].age\": 7, \"guests[0].allergies\": [\"egg\"]}")).hasStatusOk().bodyJson()
                .convertTo(Party.class).isEqualTo(party);
        assertThat(http.get().uri("/party?guests[0].name=Ann")).bodyJson()
                .extractingPath("$._links.again.href").isEqualTo("/party?guests%5B0%5D%5Bname%5D=Ann");
        assertThat(http.get().uri("/party?guests.0.name=Ann")).hasStatus(400).bodyJson()
                .extractingPath("$.errors[0].message").asString().contains("guests[0][name]");
    }

    @Test
    void theLinksOfHalHaveTheRows() {
        var query = "guests%5B0%5D%5Bname%5D=Ann&guests%5B0%5D%5Ballergies%5D=egg";
        var links = assertThat(http.get().uri("/party?guests[0][name]=Ann&guests[0][allergies]=egg&guests[0][other]=x&other[0][a]=1")).bodyJson();

        links.extractingPath("$._links.again.href").isEqualTo("/party?" + query);
        links.extractingPath("$._links.invite.href").isEqualTo("/party?" + query + "{&place}");
        links.extractingPath("$._links.self.href").asString().startsWith("/party?" + query).doesNotContain("%5Ba%5D");
    }

    /** The nearest sentence, and of several rules the one for the rule that is broken. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "{'place': 'hall'}                                          | guests           | minItems  | Bring somebody",
            "{'place': 'hall', 'guests': [{'name': 'Ann', 'age': 200}]} | guests.0.age     | maximum   | An age is up to 150",
            "{'place': 'hall', 'guests': [{'name': 'Annabella'}]}       | guests.0.name    | maxLength | Write a short name",
            "{'place': 'x', 'guests': [{'name': 'Ann'}]}                | place            | minLength | Choose a place",
            "{'place': 'hall', 'guests': [{'name': 'Ann', 'allergies': ['']}]} | guests.0.allergies.0 | minLength | This row does not fit"})
    void aSchemaHasTheSentenceForWhatDoesNotFit(String json, String field, String type, String message) {
        var answer = assertThat(post(json.replace('\'', '"'))).hasStatus(400).bodyJson();

        answer.extractingPath("$.errors.length()").isEqualTo(1);
        answer.extractingPath("$.errors[0]").isEqualTo(Map.of("field", field, "type", type, "message", message));
    }

    /** A translation, or another word for one resource. What is said of any field is for one that has no sentence of its own. */
    @Test
    void onlyAMessageThatNamesTheFieldComesBeforeTheSentenceOfTheSchema() {
        assertThat(post("{\"place\": \"a place that is much too long\", \"guests\": [{\"name\": \"Ann\"}]}")).hasStatus(400).bodyJson()
                .extractingPath("$.errors[0].message").isEqualTo("The name of the place is too long");
        assertThat(post("{\"place\": \"hall\", \"guests\": [{\"name\": \"Ann\", \"age\": \"x\"}]}")).hasStatus(400).bodyJson()
                .extractingPath("$.errors[0].message").isEqualTo("Not the right kind of value");
    }

    /** A null is written into the JSON a schema sees, so it breaks the type; what may not be null does not get there. */
    @Test
    void aMissingFieldThatMayBeNullHasTheSentenceForItsType() {
        assertThat(post("{\"guests\": [{\"name\": \"Ann\"}]}")).hasStatus(400).bodyJson()
                .extractingPath("$.errors[0]").isEqualTo(Map.of("field", "place", "type", "type", "message", "Choose a place"));
        assertThat(post("{\"place\": \"hall\", \"guests\": [{\"age\": 7}]}")).hasStatus(400).bodyJson()
                .extractingPath("$.errors[0]").isEqualTo(Map.of("field", "guests.0.name", "type", "required", "message", "The parameter guests.0.name is required"));
    }
}
