package orders.resource.app;

import bear.resource.Resource;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import orders.domain.OrderQuery;
import orders.domain.OrderStatus;
import org.jspecify.annotations.Nullable;

/** @param from the states each transition starts from, by its rel, as the WHERE of its statement has them */
record OrderTransitions(Map<String, Set<OrderStatus>> from) {
    /** The order with the links its state allows. */
    Resource<OrderState> offer(OrderQuery orders, String orderId, Function<OrderStatus, @Nullable String> nextStep) {
        return orders.order(orderId)
                .map(order -> Resource.ok(OrderState.of(order, orders.orderLines(orderId), nextStep.apply(order.status())))
                        .withhold(notFrom(order.status())))
                .orElseGet(() -> Problems.orderNotFound(orderId));
    }

    private String[] notFrom(OrderStatus status) {
        return from.entrySet().stream().filter(transition -> !transition.getValue().contains(status)).map(Map.Entry::getKey).toArray(String[]::new);
    }
}
