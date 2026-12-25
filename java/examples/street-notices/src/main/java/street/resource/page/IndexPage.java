package street.resource.page;

import bear.resource.Resource;
import bear.resource.ResourceUri;

/** The application opens on the notice list. */
@ResourceUri("page://self/")
class IndexPage {
    Resource<Void> onGet() {
        return Resource.seeOther("/notices");
    }
}
