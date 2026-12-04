package giftshop.catalog.product;

import giftshop.catalog.ProductShelf;
import giftshop.catalog.SellableProduct;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** {@link ProductShelf} for the bag and orders, backed by products and the {@link StockLedger}. */
@Service
@Transactional(readOnly = true)
class ProductShelfService implements ProductShelf {

    private final ProductRepository products;
    private final StockLedger ledger;

    ProductShelfService(ProductRepository products, StockLedger ledger) {
        this.products = products;
        this.ledger = ledger;
    }

    @Override
    public Optional<SellableProduct> findBySlug(String slug) {
        return products.findBySlug(slug).map(product -> sellable(product.standardOption()));
    }

    @Override
    public Map<UUID, SellableProduct> findByOptionIds(Collection<UUID> optionIds) {
        if (optionIds.isEmpty()) {
            return Map.of();
        }
        return products.findOptionsByIds(optionIds).stream()
                .map(ProductShelfService::sellable)
                .collect(Collectors.toMap(SellableProduct::optionId, Function.identity()));
    }

    @Override
    @Transactional
    public Optional<Integer> takeForOrder(UUID optionId, int quantity, UUID orderId, UUID orderLineId) {
        return ledger.takeForOrder(optionId, quantity, orderId, orderLineId);
    }

    @Override
    @Transactional
    public void returnFromCancelledOrder(UUID optionId, int quantity, UUID orderId, UUID orderLineId, UUID actorId) {
        ledger.returnFromCancelledOrder(optionId, quantity, orderId, orderLineId, actorId);
    }

    @Override
    public long countRunningLow() {
        return products.countRunningLow();
    }

    private static SellableProduct sellable(ProductOption option) {
        Product product = option.getProduct();
        return new SellableProduct(option.getId(), product.getId(), product.getSlug(), product.getName(), option.getName(),
                option.getSku(), option.getPrice(), option.getCompareAtPrice(), product.mainImageKey(),
                option.getStockOnHand(), product.getStatus() == ProductStatus.ACTIVE && option.isActive(),
                product.isGiftWrappable(), product.isPerishable());
    }
}
