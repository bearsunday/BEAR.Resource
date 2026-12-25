package orders.domain;

import bear.mediaquery.DbQuery;
import java.util.List;
import java.util.Optional;

public interface ProductQuery {
    @DbQuery("product_list")
    List<Product> products();

    @DbQuery("product_item")
    Optional<Product> product(String productId);
}
