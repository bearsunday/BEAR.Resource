package bear.resource.openapi;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.openapi.shop.ShopApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import tools.jackson.databind.JsonNode;

/** The codes of the stories, whose record has the shops of {@link OpenApiTest}. */
@SpringBootTest(classes = ShopApplication.class, properties = {"bear.resource.http.app=/", "bear.resource.openapi.stories=src/test/resources/stories"})
@Import(FitsOpenApi.class)
class StoryCodesTest {
    @Autowired
    private FitsOpenApi api;

    private JsonNode answers(String operation) {
        return api.document().at("/paths/~1" + operation + "/responses");
    }

    @Test
    void theCodesTheStoriesSawTakeThePlaceOfTheRange() throws Exception {
        assertThat(answers("shop/get").propertyNames()).containsExactly("200", "400", "404", "5XX", "default");
        assertThat(answers("shop/post").propertyNames()).containsExactly("201", "400", "409", "5XX", "default");
        assertThat(answers("shop/post").at("/201/content").isMissingNode()).isFalse();
        assertThat(answers("shop/post").at("/201/headers/Location").isMissingNode()).isFalse();
        assertThat(answers("shop/post").at("/409/description").asString()).isEqualTo("Refused, and why. Seen in the story user-cannot-note-a-shop-that-is-closed.");
        assertThat(api.validateDocument()).isEmpty();
        assertThat(api.dangling()).isEmpty();
    }

    /** A fault is no answer to count on, so the search has been seen to answer nothing. */
    @Test
    void whatNoStorySawStaysAsItIsDeclared() {
        assertThat(answers("search/get").propertyNames()).containsExactly("2XX", "400", "5XX", "default");
    }
}
