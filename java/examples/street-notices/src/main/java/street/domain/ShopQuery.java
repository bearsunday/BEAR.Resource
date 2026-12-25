package street.domain;

import bear.mediaquery.DbQuery;
import java.util.List;
import java.util.Optional;

public interface ShopQuery {
    @DbQuery("shop_item")
    Optional<Shop> item(int shopId);

    /** Every shop, in the order of the street. */
    @DbQuery("shop_list")
    List<Shop> list();
}
