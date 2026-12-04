package giftshop.catalog.product;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface ProductRepository extends JpaRepository<Product, UUID>, JpaSpecificationExecutor<Product> {

    List<Product> findAllByOrderByUpdatedAtDesc();

    Optional<Product> findBySlugAndStatus(String slug, ProductStatus status);

    boolean existsBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, UUID id);

    long countByStatus(ProductStatus status);

    Optional<Product> findBySlug(String slug);

    @Query("select o from ProductOption o join fetch o.product where o.id in :optionIds")
    List<ProductOption> findOptionsByIds(Collection<UUID> optionIds);

    @Query("""
            select count(o) from ProductOption o
            where o.product.status = giftshop.catalog.product.ProductStatus.ACTIVE and o.stockOnHand <= o.lowStockAlert
            """)
    long countRunningLow();

    /** Products whose name, brand or short description has words starting with all the given words. */
    @Query(nativeQuery = true, value = "select id from products where search_vector @@ to_tsquery('simple', :query)")
    List<UUID> findIdsMatching(String query);

    @Query("select count(o) > 0 from ProductOption o where lower(o.sku) = lower(:sku)")
    boolean existsBySku(String sku);

    @Query("select count(o) > 0 from ProductOption o where lower(o.sku) = lower(:sku) and o.product.id <> :productId")
    boolean existsBySkuOnOtherProduct(String sku, UUID productId);

    /** True once a product has been ordered; its order history must keep pointing at it. */
    @Query(nativeQuery = true, value = """
            select exists (select 1 from order_items where product_id = :productId)
                or exists (select 1 from order_items i join product_variants v on v.id = i.variant_id
                           where v.product_id = :productId)
            """)
    boolean hasBeenOrdered(UUID productId);

    @Modifying
    @Query(nativeQuery = true, value = """
            delete from cart_items where variant_id in (select id from product_variants where product_id = :productId)
            """)
    void removeFromCarts(UUID productId);

    /** Shop listing filters. Combine with {@link Specification#allOf}. */
    final class ShopFilters {

        private ShopFilters() {
        }

        static Specification<Product> inTheShop() {
            return (product, query, builder) -> builder.equal(product.get("status"), ProductStatus.ACTIVE);
        }

        static Specification<Product> inCategory(UUID categoryId) {
            return (product, query, builder) -> builder.isMember(categoryId, product.get("categoryIds"));
        }

        static Specification<Product> forOccasion(UUID occasionId) {
            return (product, query, builder) -> builder.isMember(occasionId, product.get("occasionIds"));
        }

        static Specification<Product> featured() {
            return (product, query, builder) -> builder.isTrue(product.get("featured"));
        }

        static Specification<Product> withIdIn(Collection<UUID> ids) {
            return (product, query, builder) -> ids.isEmpty() ? builder.disjunction() : product.get("id").in(ids);
        }

        /** Price from min to max (either may be null). Every product has one option, so the join adds no rows. */
        static Specification<Product> pricedBetween(BigDecimal min, BigDecimal max) {
            return (product, query, builder) -> {
                var price = product.join("options").<BigDecimal>get("price");
                if (min != null && max != null) {
                    return builder.between(price, min, max);
                }
                return min != null ? builder.greaterThanOrEqualTo(price, min) : builder.lessThanOrEqualTo(price, max);
            };
        }
    }
}
