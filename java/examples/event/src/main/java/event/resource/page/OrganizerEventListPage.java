package event.resource.page;

import bear.resource.Default;
import bear.resource.Embed;
import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import org.jspecify.annotations.Nullable;

@ResourceUri("page://self/organizer-events")
class OrganizerEventListPage {
    private final ResourceClient client;

    OrganizerEventListPage(ResourceClient client) {
        this.client = client;
    }

    @Embed(rel = Embed.SELF, src = "app://self/organizer-events{?page}")
    Resource<Void> onGet(@Default("1") int page) {
        return Resource.empty();
    }

    Resource<Object> onPost(
            @Nullable String title,
            @Nullable String startsAt,
            @Nullable String endsAt,
            @Nullable String place,
            @Nullable String capacity,
            @Nullable String description) {
        return Answer.to(client, Method.POST, "app://self/organizer-events", Answer.form(
                "title", title, "startsAt", JapanInput.toUtc(startsAt), "endsAt", JapanInput.toUtc(endsAt),
                "place", place, "capacity", capacity, "description", description));
    }
}
