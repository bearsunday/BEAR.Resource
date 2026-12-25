package orders.resource.app;

import static bear.resource.Method.PUT;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.util.Map;
import java.util.Set;
import orders.domain.OrderQuery;
import orders.domain.OrderStatus;

@ResourceUri("app://self/shop-order")
class ShopOrderResource {
    private static final OrderTransitions TRANSITIONS = new OrderTransitions(Map.of(
            "doShipOrder", Set.of(OrderStatus.PAID),
            "doRefundOrder", Set.of(OrderStatus.SHIPPED, OrderStatus.RECEIVED)));

    private final OrderQuery orders;

    ShopOrderResource(OrderQuery orders) {
        this.orders = orders;
    }

    @Link(rel = "goShopOrderList", href = "app://self/shop-orders")
    @Link(rel = "doShipOrder", href = "app://self/shop-order-shipment{?orderId,trackingNumber}", method = PUT)
    @Link(rel = "doRefundOrder", href = "app://self/shop-order-refund{?orderId}", method = PUT)
    @JsonSchema("order.json")
    Resource<OrderState> onGet(String orderId) {
        return TRANSITIONS.offer(orders, orderId, status -> status == OrderStatus.PAID ? "doShipOrder" : null);
    }
}
