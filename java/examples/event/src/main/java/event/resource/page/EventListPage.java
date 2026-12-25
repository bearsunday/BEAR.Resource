package event.resource.page;

import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("page://self/events")
class EventListPage {
    @Embed(rel = Embed.SELF, src = "app://self/events")
    Resource<Void> onGet() {
        return Resource.empty();
    }
}
