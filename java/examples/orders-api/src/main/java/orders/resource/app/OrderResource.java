package orders.resource.app;

import static bear.resource.Method.PUT;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import orders.domain.OrderQuery;

@ResourceUri("app://self/order")
class OrderResource {
    private final OrderQuery orders;

    OrderResource(OrderQuery orders) {
        this.orders = orders;
    }

    @Link(rel = "goEntrance", href = "app://self/")
    @Link(rel = "doPayOrder", href = "app://self/order-payment{?orderId,paymentToken}", method = PUT)
    @Link(rel = "doCancelOrder", href = "app://self/order-cancel{?orderId}", method = PUT)
    @Link(rel = "doReceiveOrder", href = "app://self/order-receipt{?orderId}", method = PUT)
    @JsonSchema("order.json")
    Resource<OrderState> onGet(String orderId) {
        return orders.order(orderId)
                .map(order -> Resource.ok(OrderState.of(order, orders.orderLines(orderId))))
                .orElseGet(() -> Problems.orderNotFound(orderId));
    }
}
