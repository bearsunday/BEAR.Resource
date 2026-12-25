package orders.domain;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.json.JsonMapper;

/** The Fake data: the memory and the database both start from it. */
final class FakeData {
    private FakeData() {
    }

    record CartLine(String productId, int quantity) {
    }

    record CartRow(String cartId, List<CartLine> lines) {
    }

    record OrderRow(
            String orderId,
            String cartId,
            OrderStatus status,
            String address,
            List<Line> lines,
            int total,
            Instant placedAt,
            @Nullable Instant paidAt,
            @Nullable Instant shippedAt,
            @Nullable String trackingNumber,
            @Nullable Instant closedAt) {
        Order order() {
            return new Order(orderId, status, address, total, placedAt, paidAt, shippedAt, trackingNumber, closedAt);
        }
    }

    static List<Product> products() {
        return load("fake/product.jsonl", Product.class);
    }

    static List<CartRow> carts() {
        return load("fake/cart.jsonl", CartRow.class);
    }

    static List<OrderRow> orders() {
        return load("fake/order.jsonl", OrderRow.class);
    }

    private static String read(String path) {
        try {
            return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static <T> List<T> load(String path, Class<T> type) {
        return read(path).lines().map(line -> JsonMapper.shared().readValue(line, type)).toList();
    }
}
