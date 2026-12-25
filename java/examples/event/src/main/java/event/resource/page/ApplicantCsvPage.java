package event.resource.page;

import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("page://self/applicants-csv")
class ApplicantCsvPage {
    @Embed(rel = Embed.SELF, src = "app://self/applicants-csv{?eventId}")
    Resource<Void> onGet(String eventId) {
        return Resource.empty();
    }
}
