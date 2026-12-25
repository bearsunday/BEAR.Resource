package street.resource.app;

import java.util.List;
import street.domain.NoticeShop;
import street.domain.Shop;

/** A shop as a notice and a form name it. */
record ShopRef(int shopId, String shopName) {
    static List<ShopRef> ofShops(List<Shop> shops) {
        return shops.stream().map(shop -> new ShopRef(shop.shopId(), shop.shopName())).toList();
    }

    static List<ShopRef> ofNotice(List<NoticeShop> shops) {
        return shops.stream().map(shop -> new ShopRef(shop.shopId(), shop.shopName())).toList();
    }
}
