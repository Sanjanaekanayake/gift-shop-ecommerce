package giftshop.catalog.product;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface ProductRepository extends JpaRepository<Product, UUID>, JpaSpecificationExecutor<Product> {

    List<Product> findAllByOrderByUpdatedAtDesc();

    Optional<Product> findBySlugAndStatus(String slug, ProductStatus status);

    boolean existsBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, UUID id);

    long countByStatus(ProductStatus status);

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
    }
}
