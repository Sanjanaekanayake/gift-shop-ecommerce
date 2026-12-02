package giftshop.catalog.category;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface CategoryRepository extends JpaRepository<Category, UUID> {

    List<Category> findAllByOrderByDisplayOrderAscNameAsc();

    List<Category> findByActiveTrueOrderByDisplayOrderAscNameAsc();

    Optional<Category> findBySlugAndActiveTrue(String slug);

    Optional<Category> findBySlug(String slug);

    boolean existsBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, UUID id);

    @Query("select coalesce(max(c.displayOrder), -1) from Category c")
    int findHighestDisplayOrder();

    /** True while products or sub-categories still point at the category, so it cannot be deleted. */
    @Query(nativeQuery = true, value = """
            select exists (select 1 from product_categories where category_id = :id)
                or exists (select 1 from categories where parent_id = :id)
            """)
    boolean isInUse(UUID id);
}
