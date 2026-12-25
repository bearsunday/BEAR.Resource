package shopper;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/** Buys one thing from a shop, of which it knows one URL. */
public final class Shopper {
    private final State entrance;

    public Shopper(URI entrance) {
        this.entrance = State.open(entrance);
    }

    /** @return the number of the order, to go on with later */
    public String order(String productName, int quantity, String address) {
        var known = new HashMap<String, Object>(Map.of("quantity", quantity, "address", address));
        row(entrance.follow("goProductList").body().path("products"), productName).properties()
                .forEach(value -> known.put(value.getKey(), value.getValue().asString()));

        return entrance.follow("doCreateCart").follow("doAddToCart", known).follow("doPlaceOrder", known)
                .body().path("orderId").asString();
    }

    /** Goes as far as it can now. Every step is offered in every state, so the status has to tell whose turn it is. */
    public State goOn(String orderId, String paymentToken) {
        var order = entrance.follow("goOrder", Map.of("orderId", orderId));
        return switch (order.body().path("status").asString()) {
            case "placed" -> order.follow("doPayOrder", Map.of("paymentToken", paymentToken));
            case "shipped" -> order.follow("doReceiveOrder");
            default -> order;
        };
    }

    private static JsonNode row(JsonNode rows, String name) {
        return rows.valueStream().filter(row -> row.path("name").asString().equals(name)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("The shop has no " + name));
    }
}
