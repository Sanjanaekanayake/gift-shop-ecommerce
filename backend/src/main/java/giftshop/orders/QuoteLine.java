package giftshop.orders;

import giftshop.catalog.SellableProduct;

import java.math.BigDecimal;

/** One bag line priced for checkout. problem is set when it cannot be ordered as it is. */
record QuoteLine(SellableProduct product, int quantity, BigDecimal lineTotal, String problem) {
}
