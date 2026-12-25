package shopper;

import java.net.URI;
import java.util.Map;

/** Orders and goes as far as it can, or goes on with an order. */
public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        if (args.length != 3 && args.length != 5) {
            System.err.println("""
                    Usage: <entrance> <payment token> <product name> <quantity> <address>
                           <entrance> <payment token> <order number>""");
            System.exit(2);
        }

        var shopper = new Shopper(URI.create(args[0]));
        var orderId = args.length == 3 ? args[2] : shopper.order(args[2], Integer.parseInt(args[3]), args[4]);
        System.out.println("Order " + orderId);
        System.out.println(shopper.goOn(orderId, Map.of("paymentToken", args[1])).body().toPrettyString());
    }
}
