package orders.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.time.Instant;
import java.util.List;
import orders.domain.OrderQuery;
import org.jspecify.annotations.Nullable;

/** What the shop has to send. */
@ResourceUri("app://self/shop-orders")
class ShopOrderListResource {
    record Row(String orderId, String address, int total, @Nullable Instant paidAt) {
    }

    record ShopOrderList(List<Row> orders) {
    }

    private final OrderQuery orders;

    ShopOrderListResource(OrderQuery orders) {
        this.orders = orders;
    }

    @Link(rel = "goShopOrder", href = "app://self/shop-order{?orderId}")
    @JsonSchema("shopOrderList.json")
    Resource<ShopOrderList> onGet() {
        return Resource.ok(new ShopOrderList(orders.toShip().stream()
                .map(order -> new Row(order.orderId(), order.address(), order.total(), order.paidAt())).toList()));
    }
}
