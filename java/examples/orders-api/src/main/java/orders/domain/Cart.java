package orders.domain;

import org.jspecify.annotations.Nullable;

/** @param orderId the order that was made of it */
public record Cart(String cartId, @Nullable String orderId) {
}
