package giftshop.orders;

/**
 * Where the parcel is. NOT_ARRANGED → ARRANGED (courier booked) → OUT_FOR_DELIVERY → DELIVERED;
 * a FAILED attempt goes out again or is RETURNED to the shop.
 */
public enum DeliveryStatus {
    NOT_ARRANGED,
    ARRANGED,
    OUT_FOR_DELIVERY,
    DELIVERED,
    FAILED,
    RETURNED;

    /** The parcel is with the courier or the customer, so the order can no longer be cancelled. */
    boolean hasLeftTheShop() {
        return this == OUT_FOR_DELIVERY || this == DELIVERED;
    }
}
