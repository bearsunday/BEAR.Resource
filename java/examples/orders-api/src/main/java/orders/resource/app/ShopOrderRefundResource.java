package orders.resource.app;

import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.time.Clock;
import orders.domain.OrderCommand;
import orders.domain.OrderQuery;
import orders.domain.OrderStatus;
import orders.domain.Payments;
import org.springframework.transaction.annotation.Transactional;

@ResourceUri("app://self/shop-order-refund")
class ShopOrderRefundResource {
    private final OrderQuery orders;
    private final OrderCommand command;
    private final Payments payments;
    private final Clock clock;

    ShopOrderRefundResource(OrderQuery orders, OrderCommand command, Payments payments, Clock clock) {
        this.orders = orders;
        this.command = command;
        this.payments = payments;
        this.clock = clock;
    }

    @Transactional
    Resource<Void> onPut(String orderId) {
        var order = orders.order(orderId);
        if (order.isEmpty()) {
            return Problems.orderNotFound(orderId);
        }

        if (command.refund(orderId, clock.instant()) == 0 && order.get().status() != OrderStatus.REFUNDED) {
            return Problems.notInThisState(order.get(), "返金できません");
        }

        payments.refund(orderId);

        return Resource.seeOther("/shop-order?orderId=" + orderId);
    }
}
