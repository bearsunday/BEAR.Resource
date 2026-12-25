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
import org.jspecify.annotations.Nullable;

@ResourceUri("app://self/order")
class OrderResource {
    private static final OrderTransitions TRANSITIONS = new OrderTransitions(Map.of(
            "doReserveStock", Set.of(OrderStatus.PLACED),
            "doPayOrder", Set.of(OrderStatus.RESERVED),
            "doCancelOrder", Set.of(OrderStatus.PLACED, OrderStatus.RESERVED, OrderStatus.PAID),
            "doReceiveOrder", Set.of(OrderStatus.SHIPPED)));

    private final OrderQuery orders;

    OrderResource(OrderQuery orders) {
        this.orders = orders;
    }

    @Link(rel = "goEntrance", href = "app://self/")
    @Link(rel = "doReserveStock", href = "app://self/order-reservation{?orderId}", method = PUT)
    @Link(rel = "doPayOrder", href = "app://self/order-payment{?orderId,paymentToken}", method = PUT)
    @Link(rel = "doCancelOrder", href = "app://self/order-cancel{?orderId}", method = PUT)
    @Link(rel = "doReceiveOrder", href = "app://self/order-receipt{?orderId}", method = PUT)
    @JsonSchema("order.json")
    Resource<OrderState> onGet(String orderId) {
        return TRANSITIONS.offer(orders, orderId, OrderResource::nextStep);
    }

    /** What the shop waits for from the customer, by the rel of its link. */
    private static @Nullable String nextStep(OrderStatus status) {
        return switch (status) {
            case PLACED -> "doReserveStock";
            case RESERVED -> "doPayOrder";
            case SHIPPED -> "doReceiveOrder";
            case PAID, RECEIVED, CANCELLED, REFUNDED -> null;
        };
    }
}
