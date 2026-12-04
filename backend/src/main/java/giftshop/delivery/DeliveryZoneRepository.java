package giftshop.delivery;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

interface DeliveryZoneRepository extends JpaRepository<DeliveryZone, UUID> {

    List<DeliveryZone> findAllByOrderByDisplayOrderAscNameAsc();

    List<DeliveryZone> findByActiveTrueOrderByDisplayOrderAscNameAsc();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, UUID id);

    @Query("select coalesce(max(z.displayOrder), 0) from DeliveryZone z")
    int findHighestDisplayOrder();

    /** Orders and saved addresses keep pointing at their zone, so a used zone can only be switched off. */
    @Query(nativeQuery = true, value = """
            select exists (select 1 from orders where zone_id = :zoneId)
                or exists (select 1 from addresses where zone_id = :zoneId)
            """)
    boolean isInUse(UUID zoneId);
}
