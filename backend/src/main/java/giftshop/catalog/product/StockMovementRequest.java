package giftshop.catalog.product;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * A stock change the admin records. For ADJUSTMENT the quantity is the counted stock (the new total);
 * for RESTOCK, DAMAGED and EXPIRED it is how many items arrived or were removed.
 */
record StockMovementRequest(
        @NotNull(message = "Choose what happened.")
        StockMovementType type,

        @Min(value = 0, message = "Cannot be negative.")
        @Max(value = 100_000, message = "Enter at most {value}.")
        int quantity,

        @Size(max = 255, message = "Use at most {max} characters.")
        String reason) {
}
