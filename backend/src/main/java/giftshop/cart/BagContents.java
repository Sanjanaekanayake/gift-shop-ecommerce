package giftshop.cart;

import java.util.List;
import java.util.UUID;

/** What is in a bag, for checkout: which product options and how many. Prices are looked up fresh. */
public record BagContents(UUID bagId, List<Line> lines) {

    public record Line(UUID optionId, int quantity) {
    }

    public boolean isEmpty() {
        return lines.isEmpty();
    }
}
