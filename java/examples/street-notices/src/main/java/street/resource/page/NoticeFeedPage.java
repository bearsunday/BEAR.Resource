package street.resource.page;

import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;

/** Read as HAL by the homepage of the shopping street, from any site: {@code NoticeFeedView} draws it. */
@ResourceUri("page://self/notice-feed")
class NoticeFeedPage {
    @Embed(rel = Embed.SELF, src = "app://self/notice-feed")
    Resource<Void> onGet() {
        return Resource.empty();
    }
}
