package giftshop.orders;

import java.util.UUID;

/**
 * A customer placed an order. Published in the order's transaction; Spring Modulith stores it with the
 * order (event_publication table), so listeners such as the confirmation email run even after a restart.
 */
public record OrderPlaced(UUID orderId, String orderNumber) {
}
