package giftshop.catalog.product;

import giftshop.media.ImageUploads;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** One row of the admin product list. */
record ProductAdminSummary(
        UUID id,
        String name,
        String slug,
        ProductStatus status,
        boolean featured,
        BigDecimal price,
        BigDecimal compareAtPrice,
        String sku,
        int stockOnHand,
        int lowStockAlert,
        String imageUrl,
        List<String> categoryNames,
        Instant updatedAt) {

    static ProductAdminSummary from(Product product, List<String> categoryNames) {
        ProductOption option = product.standardOption();
        return new ProductAdminSummary(product.getId(), product.getName(), product.getSlug(), product.getStatus(),
                product.isFeatured(), option.getPrice(), option.getCompareAtPrice(), option.getSku(),
                option.getStockOnHand(), option.getLowStockAlert(), ImageUploads.publicUrl(product.mainImageKey()),
                categoryNames, product.getUpdatedAt());
    }
}
