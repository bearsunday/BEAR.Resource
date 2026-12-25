package bear.resource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** One request must not keep a processor busy, or fill the stack, by the names it has. */
class FieldLimitsTest {
    private static final AppUri PARTY = AppUri.parse("app://self/party");

    private static void refused(Map<String, ?> query) {
        assertThatThrownBy(() -> assertTimeoutPreemptively(Duration.ofSeconds(5), () -> PARTY.withQuery(query)))
                .isInstanceOfSatisfying(ResourceException.class, e -> assertThat(e.code()).isEqualTo(400));
    }

    @ParameterizedTest
    @ValueSource(strings = {"[]", "[1]", "[0][a]", "[a]", "[", "]", "[1", "a", "あ"})
    void aLongNameIsRefusedWhateverIsInIt(String part) {
        refused(Map.of("a" + part.repeat(50_000 / part.length()), "x"));
    }

    @Test
    void aNameAsLongAsTheLimitIsRead() {
        assertThat(PARTY.withQuery(Map.of("a".repeat(256), "x")).query()).hasSize(1);
        refused(Map.of("a".repeat(257), "x"));
        assertThat(PARTY.withQuery(Map.of("a" + "[]".repeat(127), "x")).query()).isEqualTo(Map.of("a", List.of("x")));
    }

    /** {@code [{"a": [{"a": …}]}]}: the name of each value in it would have all the names around it. */
    @Test
    void rowsInRowsInRowsAreRefused() {
        refused(Map.of("a", rows(17)));
        refused(Map.of("a" + "[0][a]".repeat(17), "x"));
        assertThat(PARTY.withQuery(Map.of("a", rows(16)))).isEqualTo(PARTY.withQuery(Map.of("a" + "[0][a]".repeat(16), "x")));
    }

    private static Object rows(int depth) {
        return depth == 0 ? "x" : List.of(Map.of("a", rows(depth - 1)));
    }

    /** JSON has no limit of names, as a form has. */
    @ParameterizedTest
    @ValueSource(strings = {"a[%d]", "a[%d][b]"})
    void theTimeOfManyRowsIsThatOfTheirNumber(String name) {
        var query = new LinkedHashMap<String, String>();
        for (var i = 0; i < 200_000; i++) {
            query.put(name.formatted(i), "x");
        }

        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> assertThat((List<?>) PARTY.withQuery(query).query().get("a")).hasSize(200_000));
    }
}
