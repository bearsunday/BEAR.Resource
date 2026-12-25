package clinic.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import java.util.LinkedHashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Passes a form on to the app resource, and answers the browser with what that says. */
final class Answer {
    private Answer() {
    }

    /** Sends the browser to where the app resource points, or shows why it refused. An input that does not fit is left to error.html. */
    static Resource<Object> to(ResourceClient client, Method method, String uri, Map<String, @Nullable String> form) {
        var app = client.request(method, uri, form);
        var location = app.resource().location();

        return location != null ? Resource.seeOther(location) : Resource.refused(app.code(), app.content());
    }

    /** The fields of a form by name; one that was not sent stays null and is not sent on. A browser sends a new line as two characters. */
    static Map<String, @Nullable String> form(@Nullable String... namesAndValues) {
        var form = new LinkedHashMap<String, @Nullable String>();
        for (int i = 0; i < namesAndValues.length; i += 2) {
            var value = namesAndValues[i + 1];
            form.put(String.valueOf(namesAndValues[i]), value == null ? null : value.isBlank() ? "" : value.replace("\r\n", "\n"));
        }

        return form;
    }
}
