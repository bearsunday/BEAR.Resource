package orders.domain;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/** Takes no money, and refuses {@code tok_declined}. */
@Component
public class SandboxPayments implements Payments {
    private final Map<String, Integer> charged = new ConcurrentHashMap<>();

    @Override
    public boolean charge(String orderId, String paymentToken, int amount) {
        if (paymentToken.equals("tok_declined")) {
            return false;
        }

        charged.putIfAbsent(orderId, amount);

        return true;
    }

    @Override
    public void refund(String orderId) {
        charged.computeIfPresent(orderId, (id, amount) -> 0);
    }

    /** What is held for an order now. */
    public int held(String orderId) {
        return charged.getOrDefault(orderId, 0);
    }

    void reset() {
        charged.clear();
    }
}
