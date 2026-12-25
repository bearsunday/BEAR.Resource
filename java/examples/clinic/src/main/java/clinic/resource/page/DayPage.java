package clinic.resource.page;

import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

@ResourceUri("page://self/day")
class DayPage {
    @Embed(rel = Embed.SELF, src = "app://self/day{?date}")
    Resource<Void> onGet(@Nullable LocalDate date) {
        return Resource.empty();
    }
}
