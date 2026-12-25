package clinic.resource.page;

import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

@ResourceUri("page://self/slots")
class SlotListPage {
    @Embed(rel = Embed.SELF, src = "app://self/slots{?doctorId,date}")
    Resource<Void> onGet(@Nullable Integer doctorId, @Nullable LocalDate date) {
        return Resource.empty();
    }
}
