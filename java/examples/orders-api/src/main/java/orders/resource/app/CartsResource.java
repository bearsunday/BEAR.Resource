package orders.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import orders.domain.CartCommand;
import orders.domain.IdGenerator;

@ResourceUri("app://self/carts")
class CartsResource {
    record CartRef(String cartId) {
    }

    private final CartCommand carts;
    private final IdGenerator ids;

    CartsResource(CartCommand carts, IdGenerator ids) {
        this.carts = carts;
        this.ids = ids;
    }

    @Link(rel = "goCart", href = "app://self/cart{?cartId}")
    @JsonSchema("cartRef.json")
    Resource<CartRef> onPost() {
        var cartId = ids.next();
        carts.addCart(cartId);

        return Resource.created("/cart?cartId=" + cartId, new CartRef(cartId));
    }
}
