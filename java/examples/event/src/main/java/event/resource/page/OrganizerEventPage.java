package event.resource.page;

import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("page://self/organizer-event")
class OrganizerEventPage {
    @Embed(rel = Embed.SELF, src = "app://self/organizer-event{?eventId}")
    Resource<Void> onGet(String eventId) {
        return Resource.empty();
    }
}
