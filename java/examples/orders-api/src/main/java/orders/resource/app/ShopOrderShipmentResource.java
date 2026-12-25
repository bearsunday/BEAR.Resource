package orders.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.time.Clock;
import orders.domain.OrderCommand;
import orders.domain.OrderQuery;
import orders.domain.OrderStatus;
import org.springframework.transaction.annotation.Transactional;

@ResourceUri("app://self/shop-order-shipment")
class ShopOrderShipmentResource {
    private final OrderQuery orders;
    private final OrderCommand command;
    private final Clock clock;

    ShopOrderShipmentResource(OrderQuery orders, OrderCommand command, Clock clock) {
        this.orders = orders;
        this.command = command;
        this.clock = clock;
    }

    @Transactional
    @JsonSchema(params = "order_ship.json")
    Resource<Void> onPut(String orderId, String trackingNumber) {
        var order = orders.order(orderId);
        if (order.isEmpty()) {
            return Problems.orderNotFound(orderId);
        }

        if (command.ship(orderId, trackingNumber, clock.instant()) == 0 && order.get().status() != OrderStatus.SHIPPED) {
            return Problems.notInThisState(order.get(), "送れません");
        }

        return Resource.seeOther("/shop-order?orderId=" + orderId);
    }
}
