package giftshop.orders;

import giftshop.cart.BagContents;
import giftshop.catalog.ProductShelf;
import giftshop.catalog.SellableProduct;
import giftshop.delivery.DeliveryPlanner;
import giftshop.delivery.ZoneDetails;
import giftshop.settings.ShopRules;
import giftshop.settings.StoreSettings;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Works out what an order costs from the bag, today's prices and the shop's rules:
 * subtotal + gift wrapping + delivery (free from the threshold) = total.
 */
@Service
@Transactional(readOnly = true)
class CheckoutQuotes {

    private final ProductShelf shelf;
    private final DeliveryPlanner delivery;
    private final StoreSettings settings;

    CheckoutQuotes(ProductShelf shelf, DeliveryPlanner delivery, StoreSettings settings) {
        this.shelf = shelf;
        this.delivery = delivery;
        this.settings = settings;
    }

    /** zoneId may be null (no area chosen yet): the delivery fee is then left out. */
    Quote quote(BagContents bag, UUID zoneId, boolean giftWrap) {
        ZoneDetails zone = zoneId == null ? null : delivery.zone(zoneId);
        return quote(bag, zone, giftWrap, settings.current());
    }

    Quote quote(BagContents bag, ZoneDetails zone, boolean giftWrap, ShopRules rules) {
        Map<UUID, SellableProduct> products = shelf.findByOptionIds(bag.lines().stream().map(BagContents.Line::optionId).toList());
        List<QuoteLine> lines = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO.setScale(2);
        for (BagContents.Line line : bag.lines()) {
            SellableProduct product = products.get(line.optionId());
            if (product == null) {
                continue;
            }
            BigDecimal lineTotal = product.price().multiply(BigDecimal.valueOf(line.quantity()));
            String problem = problemWith(product, line.quantity());
            if (problem == null) {
                subtotal = subtotal.add(lineTotal);
            }
            lines.add(new QuoteLine(product, line.quantity(), lineTotal, problem));
        }
        boolean wrap = giftWrap && lines.stream().anyMatch(line -> line.product().giftWrappable());
        BigDecimal giftWrapFee = wrap ? rules.giftWrapFee() : BigDecimal.ZERO.setScale(2);
        boolean freeDelivery = rules.deliversFreeFrom(subtotal);
        BigDecimal deliveryFee = zone == null ? null : freeDelivery ? BigDecimal.ZERO.setScale(2) : zone.fee();
        BigDecimal grandTotal = subtotal.add(giftWrapFee).add(deliveryFee == null ? BigDecimal.ZERO : deliveryFee);
        return new Quote(lines, subtotal, giftWrapFee, deliveryFee, grandTotal, freeDelivery, rules.freeDeliveryThreshold());
    }

    static String problemWith(SellableProduct product, int quantity) {
        if (!product.inTheShop()) {
            return product.name() + " is no longer available. Please remove it from your bag.";
        }
        if (product.stockOnHand() <= 0) {
            return product.name() + " has sold out. Please remove it from your bag.";
        }
        if (quantity > product.stockOnHand()) {
            return "Only " + product.stockOnHand() + " of " + product.name() + " left. Please lower the quantity.";
        }
        return null;
    }
}
