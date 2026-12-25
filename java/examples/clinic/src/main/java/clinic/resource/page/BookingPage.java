package clinic.resource.page;

import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("page://self/booking")
class BookingPage {
    @Embed(rel = Embed.SELF, src = "app://self/booking{?bookingId}")
    Resource<Void> onGet(String bookingId) {
        return Resource.empty();
    }
}
