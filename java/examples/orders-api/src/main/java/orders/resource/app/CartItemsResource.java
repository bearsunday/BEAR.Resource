package orders.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import orders.domain.CartCommand;
import orders.domain.CartQuery;
import orders.domain.ProductQuery;
import org.springframework.transaction.annotation.Transactional;

@ResourceUri("app://self/cart-items")
class CartItemsResource {
    private final CartQuery carts;
    private final CartCommand command;
    private final ProductQuery products;

    CartItemsResource(CartQuery carts, CartCommand command, ProductQuery products) {
        this.carts = carts;
        this.command = command;
        this.products = products;
    }

    @Transactional
    @JsonSchema(params = "cart_item_add.json")
    Resource<Void> onPost(String cartId, String productId, int quantity) {
        var cart = carts.cart(cartId);
        if (cart.isEmpty()) {
            return Problems.cartNotFound(cartId);
        }

        if (cart.get().orderId() != null) {
            return Problems.cart("このカートは注文済みです", cartId);
        }

        if (products.product(productId).isEmpty()) {
            return Problems.productNotFound(productId);
        }

        return command.put(cartId, productId, quantity) == 0 ? Problems.cart("同じものは 99 個までです", cartId) : cartOf(cartId);
    }

    @Transactional
    Resource<Void> onDelete(String cartId, String productId) {
        var cart = carts.cart(cartId);
        if (cart.isEmpty()) {
            return Problems.cartNotFound(cartId);
        }

        if (cart.get().orderId() != null) {
            return Problems.cart("このカートは注文済みです", cartId);
        }

        command.remove(cartId, productId);

        return cartOf(cartId);
    }

    private static Resource<Void> cartOf(String cartId) {
        return Resource.seeOther("/cart?cartId=" + cartId);
    }
}
