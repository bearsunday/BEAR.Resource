package event.resource.page;

import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("page://self/applicants")
class ApplicantListPage {
    @Embed(rel = Embed.SELF, src = "app://self/applicants{?eventId}")
    Resource<Void> onGet(String eventId) {
        return Resource.empty();
    }
}
