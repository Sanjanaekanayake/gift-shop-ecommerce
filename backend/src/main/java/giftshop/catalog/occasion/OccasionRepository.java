package giftshop.catalog.occasion;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface OccasionRepository extends JpaRepository<Occasion, UUID> {

    List<Occasion> findAllByOrderByDisplayOrderAscNameAsc();

    List<Occasion> findByActiveTrueOrderByDisplayOrderAscNameAsc();

    Optional<Occasion> findBySlugAndActiveTrue(String slug);

    Optional<Occasion> findBySlug(String slug);

    boolean existsBySlug(String slug);

    boolean existsBySlugAndIdNot(String slug, UUID id);

    @Query("select coalesce(max(o.displayOrder), -1) from Occasion o")
    int findHighestDisplayOrder();

    /** True while products are tagged with the occasion, so it cannot be deleted. */
    @Query(nativeQuery = true, value = "select exists (select 1 from product_occasions where occasion_id = :id)")
    boolean isInUse(UUID id);
}
