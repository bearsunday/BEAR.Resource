package clinic.resource.page;

import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import org.jspecify.annotations.Nullable;

/** The slot comes from a form, so what is left out goes on to the app resource, which tells it by field. */
@ResourceUri("page://self/questionnaire")
class QuestionnairePage {
    @Embed(rel = Embed.SELF, src = "app://self/questionnaire{?doctorId,date,time}")
    Resource<Void> onGet(@Nullable String doctorId, @Nullable String date, @Nullable String time) {
        return Resource.empty();
    }
}
