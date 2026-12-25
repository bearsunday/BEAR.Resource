package street.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import bear.resource.cache.CacheableResource;
import java.util.List;
import street.domain.Shop;
import street.domain.ShopQuery;

@ResourceUri("app://self/shops")
@CacheableResource
class ShopListResource {
    record ShopListBody(List<Shop> shops) {
    }

    private final ShopQuery shops;

    ShopListResource(ShopQuery shops) {
        this.shops = shops;
    }

    @Link(rel = "goShop", href = "app://self/shop{?shopId}")
    @Link(rel = "goNoticeList", href = "app://self/notices")
    @Link(rel = "goShopList", href = "app://self/shops")
    @JsonSchema("shopList.json")
    Resource<ShopListBody> onGet() {
        return Resource.ok(new ShopListBody(shops.list()));
    }
}
