package orders.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.time.Clock;
import orders.domain.OrderCommand;
import orders.domain.OrderQuery;
import orders.domain.OrderStatus;
import orders.domain.Payments;
import org.springframework.transaction.annotation.Transactional;

@ResourceUri("app://self/order-payment")
class OrderPaymentResource {
    private final OrderQuery orders;
    private final OrderCommand command;
    private final Payments payments;
    private final Clock clock;

    OrderPaymentResource(OrderQuery orders, OrderCommand command, Payments payments, Clock clock) {
        this.orders = orders;
        this.command = command;
        this.payments = payments;
        this.clock = clock;
    }

    @Transactional
    @JsonSchema(params = "order_pay.json")
    Resource<Void> onPut(String orderId, String paymentToken) {
        var found = orders.order(orderId);
        if (found.isEmpty()) {
            return Problems.orderNotFound(orderId);
        }

        var order = found.get();
        if (order.status() == OrderStatus.PAID) {
            return Resource.seeOther("/order?orderId=" + orderId);
        }

        if (order.status() != OrderStatus.RESERVED) {
            return Problems.notInThisState(order, "払えません");
        }

        if (!payments.charge(orderId, paymentToken, order.total())) {
            return Problems.refused(402, order, "カードが使えませんでした。別のカードで払ってください");
        }

        if (command.pay(orderId, clock.instant()) == 0) {
            throw new IllegalStateException("The order " + orderId + " changed while it was paid");
        }

        return Resource.seeOther("/order?orderId=" + orderId);
    }
}
