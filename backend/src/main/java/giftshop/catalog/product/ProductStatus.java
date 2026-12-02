package giftshop.catalog.product;

/** Where a product is in its life. Only ACTIVE products are shown in the shop. */
public enum ProductStatus {
    /** Being prepared; not in the shop yet. */
    DRAFT,
    /** In the shop. */
    ACTIVE,
    /** Taken out of the shop for a while (e.g. out of season). */
    INACTIVE,
    /** No longer sold; kept because orders refer to it. */
    ARCHIVED
}
