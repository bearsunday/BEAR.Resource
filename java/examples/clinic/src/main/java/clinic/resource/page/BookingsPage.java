package clinic.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import org.jspecify.annotations.Nullable;

@ResourceUri("page://self/bookings")
class BookingsPage {
    private final ResourceClient client;

    BookingsPage(ResourceClient client) {
        this.client = client;
    }

    Resource<Object> onPost(
            @Nullable String doctorId, @Nullable String date, @Nullable String time, @Nullable String patientName, @Nullable String phone,
            @Nullable String symptoms, @Nullable String medicine) {
        return Answer.to(client, Method.POST, "app://self/bookings", Answer.form(
                "doctorId", doctorId, "date", date, "time", time, "patientName", patientName, "phone", phone,
                "symptoms", symptoms, "medicine", medicine));
    }
}
