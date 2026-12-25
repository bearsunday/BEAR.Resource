package orders.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.time.Clock;
import orders.domain.OrderCommand;
import orders.domain.OrderQuery;
import orders.domain.OrderStatus;
import orders.domain.Payments;
import orders.domain.StockCommand;
import org.springframework.transaction.annotation.Transactional;

@ResourceUri("app://self/order-payment")
class OrderPaymentResource {
    private final OrderQuery orders;
    private final OrderCommand command;
    private final StockCommand stock;
    private final Payments payments;
    private final Clock clock;

    OrderPaymentResource(OrderQuery orders, OrderCommand command, StockCommand stock, Payments payments, Clock clock) {
        this.orders = orders;
        this.command = command;
        this.stock = stock;
        this.payments = payments;
        this.clock = clock;
    }

    /** The money is the last thing that can fail, so that nobody pays for what is not there. */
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

        if (order.status() != OrderStatus.PLACED) {
            return Problems.notInThisState(order, "払えません");
        }

        if (stock.take(orderId) == 0) {
            return Problems.refused(409, order, "在庫が足りません");
        }

        if (!payments.charge(orderId, paymentToken, order.total())) {
            stock.giveBack(orderId);

            return Problems.refused(402, order, "カードが使えませんでした。別のカードで払ってください");
        }

        if (command.pay(orderId, clock.instant()) == 0) {
            throw new IllegalStateException("The order " + orderId + " changed while it was paid");
        }

        return Resource.seeOther("/order?orderId=" + orderId);
    }
}
