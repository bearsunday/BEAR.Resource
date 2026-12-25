package orders.resource.app;

import java.time.Instant;
import java.util.List;
import orders.domain.Line;
import orders.domain.Order;
import orders.domain.OrderStatus;
import org.jspecify.annotations.Nullable;

/** An order with its lines, for the customer and for the shop. */
record OrderState(
        String orderId,
        OrderStatus status,
        String address,
        List<Line> lines,
        int total,
        Instant placedAt,
        @Nullable Instant paidAt,
        @Nullable Instant shippedAt,
        @Nullable String trackingNumber,
        @Nullable Instant closedAt) {
    static OrderState of(Order order, List<Line> lines) {
        return new OrderState(
                order.orderId(), order.status(), order.address(), lines, order.total(), order.placedAt(), order.paidAt(), order.shippedAt(),
                order.trackingNumber(), order.closedAt());
    }
}
