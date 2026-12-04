package giftshop.orders;

/**
 * The order's own lifecycle. Payment and delivery have separate statuses, so a COD order can be
 * delivered while its cash is still being sorted out.
 * PLACED → CONFIRMED → PACKED → COMPLETED (delivered and paid); CANCELLED before it leaves the shop.
 */
public enum OrderStatus {
    /** Kept for card payments later; COD orders start as PLACED. */
    PENDING_PAYMENT,
    PLACED,
    CONFIRMED,
    PACKED,
    COMPLETED,
    CANCELLED;

    boolean isOpen() {
        return this != COMPLETED && this != CANCELLED;
    }
}
