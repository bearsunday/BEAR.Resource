package orders.domain;

import bear.mediaquery.DbQuery;
import java.util.List;
import java.util.Optional;

public interface CartQuery {
    @DbQuery("cart_item")
    Optional<Cart> cart(String cartId);

    /** At the prices of now. */
    @DbQuery("cart_line_list")
    List<Line> cartLines(String cartId);
}
