package orders.domain;

import bear.mediaquery.DbQuery;

public interface CartCommand {
    @DbQuery("cart_add")
    void addCart(String cartId);

    /** Adds to the quantity that is there; changes nothing and answers 0 when that makes more than 99. */
    @DbQuery("cart_line_put")
    int put(String cartId, String productId, int quantity);

    @DbQuery("cart_line_delete")
    void remove(String cartId, String productId);
}
