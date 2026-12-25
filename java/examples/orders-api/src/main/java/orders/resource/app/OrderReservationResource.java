package orders.resource.app;

import bear.resource.Resource;
import bear.resource.ResourceUri;
import orders.domain.OrderCommand;
import orders.domain.OrderQuery;
import orders.domain.OrderStatus;
import orders.domain.StockCommand;
import org.springframework.transaction.annotation.Transactional;

/** Puts the stock aside before the money is taken, so that nobody pays for what is not there. */
@ResourceUri("app://self/order-reservation")
class OrderReservationResource {
    private final OrderQuery orders;
    private final OrderCommand command;
    private final StockCommand stock;

    OrderReservationResource(OrderQuery orders, OrderCommand command, StockCommand stock) {
        this.orders = orders;
        this.command = command;
        this.stock = stock;
    }

    @Transactional
    Resource<Void> onPut(String orderId) {
        var order = orders.order(orderId);
        if (order.isEmpty()) {
            return Problems.orderNotFound(orderId);
        }

        if (order.get().status() == OrderStatus.PLACED) {
            if (stock.take(orderId) == 0) {
                return Problems.refused(409, order.get(), "在庫が足りません");
            }

            command.reserve(orderId);
        } else if (order.get().status() != OrderStatus.RESERVED) {
            return Problems.notInThisState(order.get(), "在庫を確保できません");
        }

        return Resource.seeOther("/order?orderId=" + orderId);
    }
}
