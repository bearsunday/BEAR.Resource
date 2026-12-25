package bear.resource.spring.valid;

import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Resources that say what an input is with Bean Validation. */
@SpringBootApplication
class Desk {
    record Letter(@NotBlank @Size(max = 5) String title, @Nullable @Size(min = 2) String body, List<@NotBlank String> tags) {
    }

    @ResourceUri("app://self/letter")
    static class LetterResource {
        private int written;

        Resource<Void> onPut(@Min(1) int id, @Valid Letter letter) {
            written++;

            return Resource.seeOther("/letter");
        }

        Resource<Integer> onGet() {
            return Resource.ok(written);
        }
    }

    /** Nothing asks for the constraints of the record. */
    @ResourceUri("app://self/unchecked")
    static class Unchecked {
        Resource<Void> onPut(Letter letter) {
            return Resource.seeOther("/letter");
        }
    }

    /** Only what is in the lists is constrained. */
    @ResourceUri("app://self/listed")
    static class Listed {
        Resource<Void> onPut(List<@NotBlank String> tags) {
            return Resource.seeOther("/letter");
        }

        Resource<Void> onPost(List<@Valid Letter> letters) {
            return Resource.seeOther("/letter");
        }
    }

    @ResourceUri("app://self/both")
    static class Both {
        @JsonSchema(params = "content.json")
        Resource<Void> onPut(@NotBlank String title) {
            return Resource.seeOther("/letter");
        }
    }
}
