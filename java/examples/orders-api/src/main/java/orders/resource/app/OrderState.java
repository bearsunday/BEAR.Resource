package orders.resource.app;

import java.time.Instant;
import java.util.List;
import orders.domain.Line;
import orders.domain.Order;
import orders.domain.OrderStatus;
import org.jspecify.annotations.Nullable;

/**
 * An order with its lines, for the customer and for the shop.
 *
 * @param nextStep the rel of the link the reader is expected to follow now; null when it is the turn of the other, or of nobody
 */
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
        @Nullable Instant closedAt,
        @Nullable String nextStep) {
    static OrderState of(Order order, List<Line> lines, @Nullable String nextStep) {
        return new OrderState(
                order.orderId(), order.status(), order.address(), lines, order.total(), order.placedAt(), order.paidAt(), order.shippedAt(),
                order.trackingNumber(), order.closedAt(), nextStep);
    }
}
