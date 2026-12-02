package giftshop.catalog.product;

import java.time.Instant;
import java.util.UUID;

/** One line of a product's stock history, with the name of the admin who recorded it (null for the system). */
record StockMovementResponse(
        UUID id,
        StockMovementType type,
        int quantity,
        int stockAfter,
        String reason,
        String recordedBy,
        Instant createdAt) {

    static StockMovementResponse from(StockMovement movement, String recordedBy) {
        return new StockMovementResponse(movement.getId(), movement.getType(), movement.getQuantity(),
                movement.getStockAfter(), movement.getReason(), recordedBy, movement.getCreatedAt());
    }
}
