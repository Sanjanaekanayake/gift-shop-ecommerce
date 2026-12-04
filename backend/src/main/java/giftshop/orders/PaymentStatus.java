package giftshop.orders;

/**
 * Cash on delivery: PENDING → COLLECTED (the rider has the cash) → SETTLED (the cash reached the shop).
 * Delivered without payment: DISPUTED, later COLLECTED or WRITTEN_OFF. The other values are kept for
 * card payments (PayHere) later.
 */
public enum PaymentStatus {
    PENDING,
    PROCESSING,
    PAID,
    COLLECTED,
    SETTLED,
    DISPUTED,
    WRITTEN_OFF,
    FAILED,
    CANCELLED,
    REFUNDED;

    /** Nothing more is expected from the customer. */
    boolean isResolved() {
        return this == COLLECTED || this == SETTLED || this == WRITTEN_OFF || this == PAID;
    }
}
