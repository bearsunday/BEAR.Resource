package shopper;

import java.net.URI;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import org.jspecify.annotations.Nullable;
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

    /**
     * Does what the shop waits for, one step after another, until it waits for nothing. Which steps there are, only the
     * shop knows: this program knows what it may tell when a step asks for it.
     */
    public State goOn(String orderId, Map<String, ?> known) {
        var order = entrance.follow("goOrder", Map.of("orderId", orderId));
        var done = new HashSet<String>();
        for (var step = nextStep(order); step != null; step = nextStep(order)) {
            if (!done.add(step)) {
                throw new IllegalStateException("The shop asks for " + step + " again and again");
            }

            order = order.follow(step, known);
        }

        return order;
    }

    private static @Nullable String nextStep(State order) {
        return order.body().path("nextStep").asStringOpt().orElse(null);
    }

    private static JsonNode row(JsonNode rows, String name) {
        return rows.valueStream().filter(row -> row.path("name").asString().equals(name)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("The shop has no " + name));
    }
}
