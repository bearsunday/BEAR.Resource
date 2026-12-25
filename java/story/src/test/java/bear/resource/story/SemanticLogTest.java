package bear.resource.story;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.AppUri;
import bear.resource.Method;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class SemanticLogTest {
    private final SemanticLog log = new SemanticLog(Set.of("birthDate", "phone"));

    private JsonNode request(String uri) {
        log.resourceRequest(Method.GET, AppUri.parse(uri)).close(200);

        return JsonMapper.shared().readTree(log.flush()).at("/log/0/context");
    }

    @Test
    void aNameThatContainsAHiddenOneIsHiddenHoweverItIsWritten() {
        for (var name : new String[] {"birthDate", "partnerBirthDate", "birth_date", "BIRTH-DATE"}) {
            var context = request("app://self/guest?" + name + "=2001-02-03&city=Kobe");

            assertThat(context.path("params")).isEqualTo(JsonMapper.shared().valueToTree(Map.of(name, "[FILTERED]", "city", "Kobe")));
            assertThat(context.path("replayable").asBoolean()).as("replayable").isFalse();
        }
    }

    @Test
    void theColumnOfARowIsHidden() {
        assertThat(request("app://self/party?guests[0][name]=Ann&guests[0][phone]=0123&guests[1][name]=Bob").path("params").toString())
                .isEqualTo("{\"guests\":[{\"name\":\"Ann\",\"phone\":\"[FILTERED]\"},{\"name\":\"Bob\"}]}");
        assertThat(request("app://self/party?phones=1&phones=2").path("params").toString()).as("as a whole").isEqualTo("{\"phones\":\"[FILTERED]\"}");
    }

    @Test
    void aRequestWithNothingToHideCanBeReplayed() {
        assertThat(request("app://self/guest?birthday=x").path("replayable").asBoolean()).isTrue();
    }
}
