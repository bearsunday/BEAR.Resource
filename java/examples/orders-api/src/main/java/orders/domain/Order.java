package orders.domain;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** An order without its lines. */
public record Order(
        String orderId,
        OrderStatus status,
        String address,
        int total,
        Instant placedAt,
        @Nullable Instant paidAt,
        @Nullable Instant shippedAt,
        @Nullable String trackingNumber,
        @Nullable Instant closedAt) {
}
