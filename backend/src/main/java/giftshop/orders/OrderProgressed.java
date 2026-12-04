package giftshop.orders;

import java.util.UUID;

/** Something the customer should hear about happened to their order. Stored like {@link OrderPlaced}. */
public record OrderProgressed(UUID orderId, String orderNumber, Milestone milestone) {

    public enum Milestone {
        CONFIRMED,
        OUT_FOR_DELIVERY,
        DELIVERED,
        DELIVERY_FAILED,
        CANCELLED
    }
}
