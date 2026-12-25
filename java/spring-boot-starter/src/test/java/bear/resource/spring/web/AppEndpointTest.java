package bear.resource.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@SpringBootTest(properties = "bear.resource.http=app")
@AutoConfigureMockMvc
class AppEndpointTest {
    @Autowired
    private MockMvcTester http;

    private MvcTestResult post(String json) {
        return http.post().uri("/event").contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    @Test
    void aJsonBodyFillsTheRecordInATransaction() {
        var response = assertThat(post("{\"title\": \"a\", \"date\": \"2026-01-31\", \"seats\": 2}")).hasStatus(201);

        response.hasHeader("Location", "/event").bodyJson().extractingPath("$.inTransaction").isEqualTo(true);
    }

    @Test
    void aFormFillsTheSameRecord() {
        assertThat(http.post().uri("/event").param("title", "a").param("seats", "2")).hasStatus(201);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "{\"title\": \"a\", \"seats\": 2, \"date\": null}         | 201",
            "{\"title\": \"\", \"seats\": 2}                          | 400",
            "{\"title\": \"a\", \"seats\": 0}                         | 400",
            "{\"title\": \"a\", \"seats\": \"x\"}                     | 400",
            "{\"title\": \"a\"}                                       | 400",
            "{\"title\": \"a\", \"seats\": 2, \"date\": \"2026-02-30\"} | 400",
            "{\"title\":                                              | 400",
            "[1]                                                      | 400",
            "``                                                       | 400",
    })
    void whatTheSchemaDoesNotAllowIsABadRequest(String json, int code) {
        assertThat(post(json)).hasStatus(code);
    }

    @Test
    void aBodyThatBreaksItsSchemaIsNotAnswered() {
        assertThat(http.get().uri("/event?title=a")).hasStatusOk();
        assertThat(http.get().uri("/event?title=too-long")).hasFailed();
    }

    @Test
    void aProblemIsNotTheBodyTheSchemaIsAbout() {
        assertThat(http.get().uri("/event?title=missing")).hasStatus(404).bodyJson().extractingPath("$.message").isEqualTo("none");
    }

    @Test
    void onlyWhatAResourceTakesIsThere() {
        assertThat(http.get().uri("/none")).hasStatus(404);
        assertThat(http.delete().uri("/event")).hasStatus(405);
    }
}
