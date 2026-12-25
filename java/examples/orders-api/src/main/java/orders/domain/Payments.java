package orders.domain;

/** The provider that takes the money. The order is the key: asked twice for one order, it charges or refunds once. */
public interface Payments {
    /** Whether the card was good. */
    boolean charge(String orderId, String paymentToken, int amount);

    void refund(String orderId);
}
