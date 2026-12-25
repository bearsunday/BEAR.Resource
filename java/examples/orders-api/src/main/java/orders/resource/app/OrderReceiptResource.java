package orders.resource.app;

import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.time.Clock;
import orders.domain.OrderCommand;
import orders.domain.OrderQuery;
import orders.domain.OrderStatus;
import org.springframework.transaction.annotation.Transactional;

@ResourceUri("app://self/order-receipt")
class OrderReceiptResource {
    private final OrderQuery orders;
    private final OrderCommand command;
    private final Clock clock;

    OrderReceiptResource(OrderQuery orders, OrderCommand command, Clock clock) {
        this.orders = orders;
        this.command = command;
        this.clock = clock;
    }

    @Transactional
    Resource<Void> onPut(String orderId) {
        var order = orders.order(orderId);
        if (order.isEmpty()) {
            return Problems.orderNotFound(orderId);
        }

        if (command.receive(orderId, clock.instant()) == 0 && order.get().status() != OrderStatus.RECEIVED) {
            return Problems.notInThisState(order.get(), "受け取れません");
        }

        return Resource.seeOther("/order?orderId=" + orderId);
    }
}
