package approval.resource.page;

import java.util.LinkedHashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** What a browser sent, on its way to the app resource. */
final class Form {
    private Form() {
    }

    /**
     * The fields of a form by name; one that was not sent stays null and is not sent on. A browser sends a new line as
     * two characters, which would count against the length. The pattern of the schemas takes a full-width space for a
     * character, so a field with nothing but spaces is sent on as empty.
     */
    static Map<String, @Nullable String> of(@Nullable String... namesAndValues) {
        var form = new LinkedHashMap<String, @Nullable String>();
        for (int i = 0; i < namesAndValues.length; i += 2) {
            var value = namesAndValues[i + 1];
            form.put(String.valueOf(namesAndValues[i]), value == null ? null : value.isBlank() ? "" : value.replace("\r\n", "\n"));
        }

        return form;
    }
}
