package street.resource.page;

import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import bear.resource.cache.CacheableResource;

/**
 * Read as HAL by the homepage of the shopping street, from any site: {@code NoticeFeedView} draws it.
 *
 * <p>The only page that says it is the same for everyone, so that the homepage gets a 304. The others have a layout
 * for people, and those of the office a form with a CSRF token.
 */
@ResourceUri("page://self/notice-feed")
@CacheableResource
class NoticeFeedPage {
    @Embed(rel = Embed.SELF, src = "app://self/notice-feed")
    Resource<Void> onGet() {
        return Resource.empty();
    }
}
