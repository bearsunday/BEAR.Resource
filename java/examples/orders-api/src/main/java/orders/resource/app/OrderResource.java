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

@ResourceUri("app://self/order")
class OrderResource {
    /** The states each transition starts from, as the WHERE of its statement has them. */
    private static final Map<String, Set<OrderStatus>> FROM = Map.of(
            "doPayOrder", Set.of(OrderStatus.PLACED),
            "doCancelOrder", Set.of(OrderStatus.PLACED, OrderStatus.PAID),
            "doReceiveOrder", Set.of(OrderStatus.SHIPPED));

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
                .map(order -> Resource.ok(OrderState.of(order, orders.orderLines(orderId))).withhold(cannot(order.status())))
                .orElseGet(() -> Problems.orderNotFound(orderId));
    }

    private static String[] cannot(OrderStatus status) {
        return FROM.entrySet().stream().filter(transition -> !transition.getValue().contains(status)).map(Map.Entry::getKey).toArray(String[]::new);
    }
}
