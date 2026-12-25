package orders.domain;

/** @param stock how many are left */
public record Product(String productId, String name, int price, int stock) {
}
