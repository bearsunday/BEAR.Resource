package orders.resource.app;

import bear.resource.Resource;
import java.util.Map;
import orders.domain.Order;

/** Why a request was refused. */
final class Problems {
    private Problems() {
    }

    static <T> Resource<T> orderNotFound(String orderId) {
        return Resource.notFound(Map.of("message", "その注文は見つかりません", "orderId", orderId));
    }

    static <T> Resource<T> cartNotFound(String cartId) {
        return Resource.notFound(Map.of("message", "そのカートは見つかりません", "cartId", cartId));
    }

    static <T> Resource<T> productNotFound(String productId) {
        return Resource.notFound(Map.of("message", "その品物は見つかりません", "productId", productId));
    }

    static <T> Resource<T> cart(String message, String cartId) {
        return Resource.conflict(Map.of("message", message, "cartId", cartId));
    }

    /** @param cannot what the state does not allow, as in "払えません" */
    static <T> Resource<T> notInThisState(Order order, String cannot) {
        return refused(409, order, "この注文は、今の状態では" + cannot);
    }

    static <T> Resource<T> refused(int code, Order order, String message) {
        return Resource.refused(code, Map.of("message", message, "orderId", order.orderId(), "status", order.status()));
    }
}
