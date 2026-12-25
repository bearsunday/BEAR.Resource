package orders.resource.app;

import static bear.resource.Method.POST;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;

/** The only URL a client has to know. */
@ResourceUri("app://self/")
class EntranceResource {
    record Entrance(String name) {
    }

    @Link(rel = "goProductList", href = "app://self/products")
    @Link(rel = "doCreateCart", href = "app://self/carts", method = POST)
    @Link(rel = "goOrder", href = "app://self/order{?orderId}")
    @JsonSchema("entrance.json")
    Resource<Entrance> onGet() {
        return Resource.ok(new Entrance("茶とうつわの店"));
    }
}
