package giftshop.content;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

interface BannerRepository extends JpaRepository<Banner, UUID> {

    List<Banner> findAllByOrderByPlacementAscDisplayOrderAsc();

    List<Banner> findByActiveTrueOrderByDisplayOrderAsc();

    @Query("select coalesce(max(b.displayOrder), 0) from Banner b")
    int findHighestDisplayOrder();
}
