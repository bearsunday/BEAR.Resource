package orders.resource.app;

import static bear.resource.Method.DELETE;
import static bear.resource.Method.POST;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.util.List;
import orders.domain.CartQuery;
import orders.domain.Line;

@ResourceUri("app://self/cart")
class CartResource {
    record CartState(String cartId, List<Line> lines, int total) {
    }

    private final CartQuery carts;

    CartResource(CartQuery carts) {
        this.carts = carts;
    }

    @Link(rel = "goProductList", href = "app://self/products")
    @Link(rel = "doAddToCart", href = "app://self/cart-items{?cartId,productId,quantity}", method = POST)
    @Link(rel = "doRemoveFromCart", href = "app://self/cart-items{?cartId,productId}", method = DELETE)
    @Link(rel = "doPlaceOrder", href = "app://self/orders{?cartId,address}", method = POST)
    @JsonSchema("cart.json")
    Resource<CartState> onGet(String cartId) {
        if (carts.cart(cartId).isEmpty()) {
            return Problems.cartNotFound(cartId);
        }

        var lines = carts.cartLines(cartId);

        return Resource.ok(new CartState(cartId, lines, Line.total(lines)));
    }
}
