package clinic.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import org.jspecify.annotations.Nullable;

@ResourceUri("page://self/booking-arrive")
class BookingArrivePage {
    private final ResourceClient client;

    BookingArrivePage(ResourceClient client) {
        this.client = client;
    }

    Resource<Object> onPost(@Nullable String bookingId) {
        return client.request(Method.PUT, "app://self/booking-arrive", Form.of("bookingId", bookingId)).forward();
    }
}
