package giftshop.catalog;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * A product's sellable option as the bag and checkout see it: what it is called, what it costs now and
 * how many are on the shelf.
 *
 * @param optionId  what bag lines, order lines and the stock ledger point at
 * @param imageKey  the main picture's storage key, or null
 * @param inTheShop false when the product was hidden, archived or is still a draft
 */
public record SellableProduct(
        UUID optionId,
        UUID productId,
        String slug,
        String name,
        String optionName,
        String sku,
        BigDecimal price,
        BigDecimal compareAtPrice,
        String imageKey,
        int stockOnHand,
        boolean inTheShop,
        boolean giftWrappable,
        boolean perishable) {
}
