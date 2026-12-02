package giftshop.catalog.product;

import giftshop.media.ImageUploads;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** A product as the admin form shows it, including its option's price and stock. */
record ProductAdminResponse(
        UUID id,
        String name,
        String slug,
        String shortDescription,
        String description,
        String brand,
        String tagLabel,
        ProductStatus status,
        boolean featured,
        boolean giftWrappable,
        boolean perishable,
        BigDecimal price,
        BigDecimal compareAtPrice,
        String sku,
        Integer weightGrams,
        int lowStockAlert,
        int stockOnHand,
        Set<UUID> categoryIds,
        Set<UUID> occasionIds,
        List<Image> images,
        Instant updatedAt) {

    record Image(UUID id, String url) {
    }

    static ProductAdminResponse from(Product product) {
        ProductOption option = product.standardOption();
        return new ProductAdminResponse(product.getId(), product.getName(), product.getSlug(),
                product.getShortDescription(), product.getDescription(), product.getBrand(), product.getTagLabel(),
                product.getStatus(), product.isFeatured(), product.isGiftWrappable(), product.isPerishable(),
                option.getPrice(), option.getCompareAtPrice(), option.getSku(), option.getWeightGrams(),
                option.getLowStockAlert(), option.getStockOnHand(), product.getCategoryIds(), product.getOccasionIds(),
                product.getImages().stream()
                        .map(image -> new Image(image.getId(), ImageUploads.publicUrl(image.getObjectKey())))
                        .toList(),
                product.getUpdatedAt());
    }
}
