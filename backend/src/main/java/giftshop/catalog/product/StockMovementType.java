package giftshop.catalog.product;

/** Why stock changed. Matches the movement column of inventory_transactions. */
public enum StockMovementType {
    /** New stock arrived (adds). Also used for the opening stock of a new product. */
    RESTOCK,
    /** Sold in an order (removes). Recorded by checkout. */
    SALE,
    /** A cancelled order put its stock back (adds). */
    CANCEL_RETURN,
    /** The admin counted the shelf and set the real number. */
    ADJUSTMENT,
    /** Broken or spoiled (removes). */
    DAMAGED,
    /** Past its date (removes). */
    EXPIRED;

    /** The movements an admin records by hand; SALE and CANCEL_RETURN come from orders. */
    boolean isRecordedByAdmin() {
        return this == RESTOCK || this == ADJUSTMENT || this == DAMAGED || this == EXPIRED;
    }
}
