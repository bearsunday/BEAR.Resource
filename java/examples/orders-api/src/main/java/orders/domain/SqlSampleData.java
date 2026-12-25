package orders.domain;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Makes the tables and fills an empty database. */
@Component
@Profile("!fake")
class SqlSampleData implements SampleData {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneOffset.UTC);
    private final JdbcClient jdbc;
    private final CartCommand carts;
    private final OrderCommand orders;
    private final SandboxPayments payments;
    private final TransactionTemplate transaction;

    SqlSampleData(JdbcClient jdbc, CartCommand carts, OrderCommand orders, SandboxPayments payments, TransactionTemplate transaction) {
        this.jdbc = jdbc;
        this.carts = carts;
        this.orders = orders;
        this.payments = payments;
        this.transaction = transaction;
        for (var statement : FakeData.read("schema.sql").replaceAll("--.*", "").split(";")) {
            if (!statement.isBlank()) {
                jdbc.sql(statement).update();
            }
        }

        if (jdbc.sql("SELECT COUNT(*) FROM products").query(Integer.class).single() == 0) {
            reset();
        }
    }

    @Override
    public final void reset() {
        payments.reset();
        transaction.executeWithoutResult(status -> fill());
    }

    private void fill() {
        for (var table : List.of("order_lines", "orders", "cart_lines", "carts", "products")) {
            jdbc.sql("DELETE FROM " + table).update();
        }

        for (var row : FakeData.products()) {
            jdbc.sql("INSERT INTO products (id, name, price, stock) VALUES (?, ?, ?, ?)")
                    .params(row.productId(), row.name(), row.price(), row.stock()).update();
        }

        for (var row : FakeData.carts()) {
            carts.addCart(row.cartId());
            row.lines().forEach(line -> carts.put(row.cartId(), line.productId(), line.quantity()));
        }

        for (var row : FakeData.orders()) {
            orders.addOrder(row.orderId(), row.cartId(), row.address(), row.total(), row.placedAt());
            row.lines().forEach(line -> orders.addLine(row.orderId(), line.productId(), line.name(), line.price(), line.quantity()));
            jdbc.sql("UPDATE orders SET status = ?, paid_at = ?, shipped_at = ?, tracking_number = ?, closed_at = ? WHERE id = ?")
                    .params(row.status().name().toLowerCase(Locale.ROOT), time(row.paidAt()), time(row.shippedAt()), row.trackingNumber(),
                            time(row.closedAt()), row.orderId())
                    .update();
            if (row.paidAt() != null) {
                payments.charge(row.orderId(), "tok_sample", row.total());
            }
        }
    }

    private static @Nullable String time(@Nullable Instant time) {
        return time == null ? null : TIME.format(time);
    }
}
