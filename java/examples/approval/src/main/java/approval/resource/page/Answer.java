package approval.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceException;
import bear.resource.UploadedFile;
import java.util.LinkedHashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Passes a form on to the app resource, and answers the browser with what that says. */
final class Answer {
    private Answer() {
    }

    static Resource<Object> to(ResourceClient client, Method method, String uri, Map<String, @Nullable String> form) {
        return to(client, method, uri, form, Map.of());
    }

    /** Sends the browser to where the app resource points, or shows why it refused. */
    static Resource<Object> to(
            ResourceClient client, Method method, String uri, Map<String, @Nullable String> form, Map<String, UploadedFile> files) {
        try {
            var app = client.request(method, uri, form, files);
            var location = app.resource().location();

            return location != null ? Resource.seeOther(location) : Resource.refused(app.code(), app.content());
        } catch (ResourceException e) {
            if (e.code() != 400) {
                throw e;
            }

            return Resource.refused(400, Map.of("problems", InputProblems.of(uri, String.valueOf(e.getMessage()))));
        }
    }

    /**
     * The fields of a form by name; one that was not sent stays null and is not sent on. A browser sends a new line as
     * two characters, which would count against the length. The pattern of the schemas takes a full-width space for a
     * character, so a field with nothing but spaces is sent on as empty.
     */
    static Map<String, @Nullable String> form(@Nullable String... namesAndValues) {
        var form = new LinkedHashMap<String, @Nullable String>();
        for (int i = 0; i < namesAndValues.length; i += 2) {
            var value = namesAndValues[i + 1];
            form.put(String.valueOf(namesAndValues[i]), value == null ? null : value.isBlank() ? "" : value.replace("\r\n", "\n"));
        }

        return form;
    }
}
