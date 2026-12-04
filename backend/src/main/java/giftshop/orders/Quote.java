package giftshop.orders;

import java.math.BigDecimal;
import java.util.List;

/**
 * The price of the bag as the server works it out: the browser only ever shows these numbers, it never
 * sends totals of its own. deliveryFee is null until a delivery area is chosen.
 */
record Quote(List<QuoteLine> lines, BigDecimal subtotal, BigDecimal giftWrapFee, BigDecimal deliveryFee,
        BigDecimal grandTotal, boolean freeDelivery, BigDecimal freeDeliveryThreshold) {

    boolean hasProblems() {
        return lines.stream().anyMatch(line -> line.problem() != null);
    }

    boolean anyGiftWrappable() {
        return lines.stream().anyMatch(line -> line.product().giftWrappable());
    }
}
