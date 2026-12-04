package giftshop.catalog;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The catalogue's entry point for the bag and orders: finds what can be sold and moves stock for orders.
 * Stock moves only through the stock ledger, which locks the option's row and records a ledger line
 * linked to the order line.
 */
public interface ProductShelf {

    /** The product with this web address, whatever its status (check {@link SellableProduct#inTheShop()}). */
    Optional<SellableProduct> findBySlug(String slug);

    Map<UUID, SellableProduct> findByOptionIds(Collection<UUID> optionIds);

    /**
     * Takes stock for one order line, inside the order's transaction. Succeeds only while the product is
     * in the shop and enough is on the shelf.
     *
     * @return empty when it worked; otherwise how many are left (0 when the product left the shop)
     */
    Optional<Integer> takeForOrder(UUID optionId, int quantity, UUID orderId, UUID orderLineId);

    /**
     * Puts a cancelled order line's stock back, inside the cancellation's transaction. Safe to repeat:
     * a line's stock is returned at most once.
     */
    void returnFromCancelledOrder(UUID optionId, int quantity, UUID orderId, UUID orderLineId, UUID actorId);

    /** How many products in the shop are at or below their low-stock alert level (for the dashboard). */
    long countRunningLow();
}
