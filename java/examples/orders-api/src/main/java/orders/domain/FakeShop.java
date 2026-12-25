package orders.domain;

import static java.util.Comparator.comparing;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.UnaryOperator;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** The shop in memory, for one user at a time. */
@Component
@Profile("fake")
class FakeShop implements ProductQuery, StockCommand, CartQuery, CartCommand, OrderQuery, OrderCommand, SampleData {
    private final Map<String, Product> products = new LinkedHashMap<>();
    private final Map<String, Map<String, Integer>> carts = new LinkedHashMap<>();
    private final Map<String, String> orderOfCart = new LinkedHashMap<>();
    private final Map<String, Order> orders = new LinkedHashMap<>();
    private final Map<String, List<Line>> orderLines = new LinkedHashMap<>();
    private final SandboxPayments payments;

    FakeShop(SandboxPayments payments) {
        this.payments = payments;
        reset();
    }

    @Override
    public final void reset() {
        payments.reset();
        List.of(products, carts, orderOfCart, orders, orderLines).forEach(Map::clear);
        FakeData.products().forEach(product -> products.put(product.productId(), product));
        for (var row : FakeData.carts()) {
            addCart(row.cartId());
            row.lines().forEach(line -> put(row.cartId(), line.productId(), line.quantity()));
        }

        for (var row : FakeData.orders()) {
            orders.put(row.orderId(), row.order());
            orderLines.put(row.orderId(), row.lines());
            orderOfCart.put(row.cartId(), row.orderId());
            if (row.paidAt() != null) {
                payments.charge(row.orderId(), "tok_sample", row.total());
            }
        }
    }

    @Override
    public List<Product> products() {
        return products.values().stream().sorted(comparing(Product::name).thenComparing(Product::productId)).toList();
    }

    @Override
    public Optional<Product> product(String productId) {
        return Optional.ofNullable(products.get(productId));
    }

    @Override
    public int take(String orderId) {
        var lines = orderLines(orderId);
        if (lines.stream().anyMatch(line -> products.get(line.productId()).stock() < line.quantity())) {
            return 0;
        }

        lines.forEach(line -> move(line, -line.quantity()));

        return lines.size();
    }

    @Override
    public void giveBack(String orderId) {
        orderLines(orderId).forEach(line -> move(line, line.quantity()));
    }

    private void move(Line line, int quantity) {
        products.computeIfPresent(line.productId(), (id, product) -> new Product(id, product.name(), product.price(), product.stock() + quantity));
    }

    @Override
    public Optional<Cart> cart(String cartId) {
        return carts.containsKey(cartId) ? Optional.of(new Cart(cartId, orderOfCart.get(cartId))) : Optional.empty();
    }

    @Override
    public List<Line> cartLines(String cartId) {
        return carts.get(cartId).entrySet().stream()
                .map(line -> new Line(line.getKey(), products.get(line.getKey()).name(), products.get(line.getKey()).price(), line.getValue()))
                .toList();
    }

    @Override
    public void addCart(String cartId) {
        carts.put(cartId, new TreeMap<>());
    }

    @Override
    public int put(String cartId, String productId, int quantity) {
        var lines = carts.get(cartId);
        if (lines.getOrDefault(productId, 0) + quantity > 99) {
            return 0;
        }

        lines.merge(productId, quantity, Integer::sum);

        return 1;
    }

    @Override
    public void remove(String cartId, String productId) {
        carts.get(cartId).remove(productId);
    }

    @Override
    public Optional<Order> order(String orderId) {
        return Optional.ofNullable(orders.get(orderId));
    }

    @Override
    public List<Line> orderLines(String orderId) {
        return orderLines.get(orderId).stream().sorted(comparing(Line::productId)).toList();
    }

    @Override
    public List<Order> toShip() {
        return orders.values().stream().filter(order -> order.status() == OrderStatus.PAID)
                .sorted(comparing(Order::paidAt).thenComparing(Order::orderId)).toList();
    }

    @Override
    public void addOrder(String orderId, String cartId, String address, int total, Instant placedAt) {
        orders.put(orderId, new Order(orderId, OrderStatus.PLACED, address, total, placedAt, null, null, null, null));
        orderLines.put(orderId, new ArrayList<>());
        orderOfCart.put(cartId, orderId);
    }

    @Override
    public void addLine(String orderId, String productId, String name, int price, int quantity) {
        orderLines.get(orderId).add(new Line(productId, name, price, quantity));
    }

    @Override
    public int reserve(String orderId) {
        return change(orderId, Set.of(OrderStatus.PLACED), order -> new Order(
                orderId, OrderStatus.RESERVED, order.address(), order.total(), order.placedAt(), null, null, null, null));
    }

    @Override
    public int pay(String orderId, Instant now) {
        return change(orderId, Set.of(OrderStatus.RESERVED), order -> new Order(
                orderId, OrderStatus.PAID, order.address(), order.total(), order.placedAt(), now, null, null, null));
    }

    @Override
    public int cancel(String orderId, Instant now) {
        return change(orderId, Set.of(OrderStatus.PLACED, OrderStatus.RESERVED, OrderStatus.PAID), order -> closed(order, OrderStatus.CANCELLED, now));
    }

    @Override
    public int ship(String orderId, String trackingNumber, Instant now) {
        return change(orderId, Set.of(OrderStatus.PAID), order -> new Order(
                orderId, OrderStatus.SHIPPED, order.address(), order.total(), order.placedAt(), order.paidAt(), now, trackingNumber, null));
    }

    @Override
    public int receive(String orderId, Instant now) {
        return change(orderId, Set.of(OrderStatus.SHIPPED), order -> closed(order, OrderStatus.RECEIVED, now));
    }

    @Override
    public int refund(String orderId, Instant now) {
        return change(orderId, Set.of(OrderStatus.SHIPPED, OrderStatus.RECEIVED), order -> closed(order, OrderStatus.REFUNDED, now));
    }

    private int change(String orderId, Set<OrderStatus> from, UnaryOperator<Order> change) {
        var order = orders.get(orderId);
        if (order == null || !from.contains(order.status())) {
            return 0;
        }

        orders.put(orderId, change.apply(order));

        return 1;
    }

    private static Order closed(Order order, OrderStatus status, Instant now) {
        return new Order(
                order.orderId(), status, order.address(), order.total(), order.placedAt(), order.paidAt(), order.shippedAt(),
                order.trackingNumber(), now);
    }
}
