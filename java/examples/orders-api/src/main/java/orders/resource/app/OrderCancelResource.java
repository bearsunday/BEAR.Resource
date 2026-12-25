package orders.resource.app;

import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.time.Clock;
import orders.domain.OrderCommand;
import orders.domain.OrderQuery;
import orders.domain.OrderStatus;
import orders.domain.Payments;
import orders.domain.StockCommand;
import org.springframework.transaction.annotation.Transactional;

@ResourceUri("app://self/order-cancel")
class OrderCancelResource {
    private final OrderQuery orders;
    private final OrderCommand command;
    private final StockCommand stock;
    private final Payments payments;
    private final Clock clock;

    OrderCancelResource(OrderQuery orders, OrderCommand command, StockCommand stock, Payments payments, Clock clock) {
        this.orders = orders;
        this.command = command;
        this.stock = stock;
        this.payments = payments;
        this.clock = clock;
    }

    @Transactional
    Resource<Void> onPut(String orderId) {
        var order = orders.order(orderId);
        if (order.isEmpty()) {
            return Problems.orderNotFound(orderId);
        }

        if (command.cancel(orderId, clock.instant()) == 0) {
            return order.get().status() == OrderStatus.CANCELLED
                    ? Resource.seeOther("/order?orderId=" + orderId)
                    : Problems.notInThisState(order.get(), "やめられません");
        }

        if (order.get().status() != OrderStatus.PLACED) {
            stock.giveBack(orderId);
        }

        if (order.get().status() == OrderStatus.PAID) {
            payments.refund(orderId);
        }

        return Resource.seeOther("/order?orderId=" + orderId);
    }
}
