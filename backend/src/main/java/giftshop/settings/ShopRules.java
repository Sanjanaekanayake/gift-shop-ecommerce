package giftshop.settings;

import java.math.BigDecimal;

/**
 * The shop's money and delivery rules, as the admin set them.
 *
 * @param giftWrapFee             added once per order when gift wrapping is chosen
 * @param freeDeliveryThreshold   orders with at least this subtotal pay no delivery fee; 0 = never free
 * @param giftMessageMaxLength    longest gift message (fixed by the database column)
 * @param orderCutoffHour         orders placed at or after this hour (Colombo time) count as next day's orders
 * @param ordersPerDeliveryWindow most orders for one date and time window; 0 = no limit
 * @param cashOnDeliveryEnabled   whether checkout is open
 */
public record ShopRules(
        BigDecimal giftWrapFee,
        BigDecimal freeDeliveryThreshold,
        int giftMessageMaxLength,
        int orderCutoffHour,
        int ordersPerDeliveryWindow,
        boolean cashOnDeliveryEnabled) {

    /** True when an order with this subtotal is delivered free. */
    public boolean deliversFreeFrom(BigDecimal subtotal) {
        return freeDeliveryThreshold.signum() > 0 && subtotal.compareTo(freeDeliveryThreshold) >= 0;
    }
}
