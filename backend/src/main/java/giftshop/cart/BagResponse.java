package giftshop.cart;

import giftshop.catalog.SellableProduct;
import giftshop.media.ImageUploads;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * The bag as the shop shows it, with today's prices. A line that cannot be ordered as it is
 * (sold out, fewer left, no longer sold) carries a problem message, and checkout waits until it is fixed.
 */
record BagResponse(List<Item> items, int itemCount, BigDecimal subtotal, boolean readyForCheckout) {

    record Item(String id, String slug, String name, String imageUrl, BigDecimal price, BigDecimal compareAtPrice,
            int quantity, BigDecimal lineTotal, int maxQuantity, boolean giftWrappable, String problem) {
    }

    static BagResponse empty() {
        return new BagResponse(List.of(), 0, BigDecimal.ZERO.setScale(2), false);
    }

    static BagResponse of(Bag bag, Map<java.util.UUID, SellableProduct> products) {
        BigDecimal subtotal = BigDecimal.ZERO.setScale(2);
        int itemCount = 0;
        boolean allFine = true;
        List<Item> items = new java.util.ArrayList<>();
        for (BagLine line : bag.getLines()) {
            SellableProduct product = products.get(line.getOptionId());
            if (product == null) {
                continue; // deleted from the catalogue; the line is removed with the product
            }
            String problem = problemWith(product, line.getQuantity());
            BigDecimal lineTotal = product.price().multiply(BigDecimal.valueOf(line.getQuantity()));
            if (problem == null) {
                subtotal = subtotal.add(lineTotal);
            } else {
                allFine = false;
            }
            itemCount += line.getQuantity();
            items.add(new Item(line.getId().toString(), product.slug(), product.name(),
                    ImageUploads.publicUrl(product.imageKey()), product.price(), product.compareAtPrice(),
                    line.getQuantity(), lineTotal, Math.min(Bags.MAX_QUANTITY, Math.max(product.stockOnHand(), 0)),
                    product.giftWrappable(), problem));
        }
        return new BagResponse(items, itemCount, subtotal, allFine && !items.isEmpty());
    }

    static String problemWith(SellableProduct product, int quantity) {
        if (!product.inTheShop()) {
            return "No longer available. Please remove it.";
        }
        if (product.stockOnHand() <= 0) {
            return "Sold out. Please remove it.";
        }
        if (quantity > product.stockOnHand()) {
            return "Only " + product.stockOnHand() + " left. Please lower the quantity.";
        }
        return null;
    }
}
