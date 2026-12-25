package sales.resource.page;

import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("page://self/")
class IndexPage {
    Resource<Void> onGet() {
        return Resource.seeOther("/imports");
    }
}
