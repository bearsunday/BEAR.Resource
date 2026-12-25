package bear.resource;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class NullableTest {
    @ResourceUri("app://self/number")
    static class Number {
        Resource<Void> onGet(@Nullable int page) {
            return Resource.empty();
        }
    }

    record Search(String word, @Nullable boolean exact) {
    }

    @ResourceUri("app://self/search")
    static class SearchResource {
        Resource<Void> onGet(Search search) {
            return Resource.empty();
        }
    }

    @ResourceUri("app://self/fine")
    static class Fine {
        Resource<Void> onGet(@Nullable Integer page, @Default("1") @Nullable int size) {
            return Resource.empty();
        }
    }

    /** Left out by a request, it would be a NullPointerException. */
    @Test
    void aPrimitiveCannotBeLeftOut() {
        assertThatThrownBy(() -> ResourceClient.of(new Number())).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("onGet()").hasMessageContaining("@Nullable int page").hasMessageContaining("@Default");
        assertThatThrownBy(() -> ResourceClient.of(new SearchResource())).hasMessageContaining("@Nullable boolean exact");
        ResourceClient.of(new Fine()).get("app://self/fine");
    }
}
