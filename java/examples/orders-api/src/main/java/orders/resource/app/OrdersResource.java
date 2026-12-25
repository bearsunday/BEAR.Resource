package orders.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.time.Clock;
import orders.domain.CartQuery;
import orders.domain.IdGenerator;
import orders.domain.Line;
import orders.domain.OrderCommand;
import org.springframework.transaction.annotation.Transactional;

@ResourceUri("app://self/orders")
class OrdersResource {
    record OrderRef(String orderId) {
    }

    private final CartQuery carts;
    private final OrderCommand orders;
    private final IdGenerator ids;
    private final Clock clock;

    OrdersResource(CartQuery carts, OrderCommand orders, IdGenerator ids, Clock clock) {
        this.carts = carts;
        this.orders = orders;
        this.ids = ids;
        this.clock = clock;
    }

    /** A cart ordered before answers with its order: the client may not have got the first answer. */
    @Transactional
    @Link(rel = "goOrder", href = "app://self/order{?orderId}")
    @JsonSchema(value = "orderRef.json", params = "order_place.json")
    Resource<OrderRef> onPost(String cartId, String address) {
        var cart = carts.cart(cartId);
        if (cart.isEmpty()) {
            return Problems.cartNotFound(cartId);
        }

        var ordered = cart.get().orderId();
        if (ordered != null) {
            return Resource.seeOther("/order?orderId=" + ordered);
        }

        var lines = carts.cartLines(cartId);
        if (lines.isEmpty()) {
            return Problems.cart("カートが空です", cartId);
        }

        var orderId = ids.next();
        orders.addOrder(orderId, cartId, address.strip(), Line.total(lines), clock.instant());
        lines.forEach(line -> orders.addLine(orderId, line.productId(), line.name(), line.price(), line.quantity()));

        return Resource.created("/order?orderId=" + orderId, new OrderRef(orderId));
    }
}
