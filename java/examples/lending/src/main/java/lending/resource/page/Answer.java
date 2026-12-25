package lending.resource.page;

import bear.resource.Resource;
import bear.resource.Response;

/** What a page answers a form with. */
final class Answer {
    private Answer() {
    }

    /** Sends the browser to where the app resource points, or shows why it refused. */
    static Resource<Object> of(Response app) {
        var location = app.resource().location();

        return location != null ? Resource.seeOther(location) : Resource.refused(app.code(), app.content());
    }
}
