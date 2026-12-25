package orders.domain;

import bear.mediaquery.DbQuery;
import java.util.List;
import java.util.Optional;

public interface OrderQuery {
    @DbQuery("order_item")
    Optional<Order> order(String orderId);

    /** As they were when ordered. */
    @DbQuery("order_line_list")
    List<Line> orderLines(String orderId);

    /** Paid and not sent, first paid first. */
    @DbQuery("order_to_ship")
    List<Order> toShip();
}
