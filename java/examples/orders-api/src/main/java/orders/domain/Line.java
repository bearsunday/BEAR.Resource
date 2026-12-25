package orders.domain;

import java.util.List;

/** So many of a product at a price. */
public record Line(String productId, String name, int price, int quantity) {
    public static int total(List<Line> lines) {
        return lines.stream().mapToInt(line -> line.price() * line.quantity()).sum();
    }
}
