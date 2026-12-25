package orders.resource.app;

import static bear.resource.Method.PUT;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import orders.domain.OrderQuery;

@ResourceUri("app://self/shop-order")
class ShopOrderResource {
    private final OrderQuery orders;

    ShopOrderResource(OrderQuery orders) {
        this.orders = orders;
    }

    @Link(rel = "goShopOrderList", href = "app://self/shop-orders")
    @Link(rel = "doShipOrder", href = "app://self/shop-order-shipment{?orderId,trackingNumber}", method = PUT)
    @Link(rel = "doRefundOrder", href = "app://self/shop-order-refund{?orderId}", method = PUT)
    @JsonSchema("order.json")
    Resource<OrderState> onGet(String orderId) {
        return orders.order(orderId)
                .map(order -> Resource.ok(OrderState.of(order, orders.orderLines(orderId))))
                .orElseGet(() -> Problems.orderNotFound(orderId));
    }
}
