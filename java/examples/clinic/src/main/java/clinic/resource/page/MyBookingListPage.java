package clinic.resource.page;

import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("page://self/my-bookings")
class MyBookingListPage {
    @Embed(rel = Embed.SELF, src = "app://self/my-bookings")
    Resource<Void> onGet() {
        return Resource.empty();
    }
}
