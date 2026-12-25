package event.resource.page;

import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("page://self/application")
class ApplicationPage {
    @Embed(rel = Embed.SELF, src = "app://self/application{?token}")
    Resource<Void> onGet(String token) {
        return Resource.empty();
    }
}
