package bear.resource.story;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.json.JsonMapper;

/** Compares the values a story names, such as {@code todos.17.done}, with a JSON body. */
final class BodyAssert {
    private BodyAssert() {
    }

    static void assertBody(String json, Map<String, Object> expected) {
        var body = JsonMapper.shared().readValue(json, Object.class);
        expected.forEach((key, value) -> assertThat(at(body, key)).as(key).isEqualTo(value));
    }

    private static @Nullable Object at(@Nullable Object body, String key) {
        var value = body;
        for (var name : key.split("\\.")) {
            if (value instanceof List<?> list) {
                assertThat(list).as(key).hasSizeGreaterThan(Integer.parseInt(name));
                value = list.get(Integer.parseInt(name));
            } else {
                assertThat(value).as(key).isInstanceOf(Map.class);
                assertThat(((Map<?, ?>) value).containsKey(name)).as(key + " is in the body").isTrue();
                value = ((Map<?, ?>) value).get(name);
            }
        }

        return value;
    }
}
