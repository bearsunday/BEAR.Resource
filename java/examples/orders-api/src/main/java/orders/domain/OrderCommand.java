package orders.domain;

import bear.mediaquery.DbQuery;
import java.time.Instant;

/** Every change names the states it starts from, and answers 0 when the order was in none of them. */
public interface OrderCommand {
    @DbQuery("order_add")
    void addOrder(String orderId, String cartId, String address, int total, Instant placedAt);

    @DbQuery("order_line_add")
    void addLine(String orderId, String productId, String name, int price, int quantity);

    /** Only a placed order. */
    @DbQuery("order_reserve")
    int reserve(String orderId);

    /** Only an order whose stock is reserved. */
    @DbQuery("order_pay")
    int pay(String orderId, Instant now);

    /** Only an order that was not sent. */
    @DbQuery("order_cancel")
    int cancel(String orderId, Instant now);

    /** Only a paid order. */
    @DbQuery("order_ship")
    int ship(String orderId, String trackingNumber, Instant now);

    /** Only a shipped order. */
    @DbQuery("order_receive")
    int receive(String orderId, Instant now);

    /** Only an order that was sent. */
    @DbQuery("order_refund")
    int refund(String orderId, Instant now);
}
