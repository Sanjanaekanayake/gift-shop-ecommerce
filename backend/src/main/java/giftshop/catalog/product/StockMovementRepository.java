package giftshop.catalog.product;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

interface StockMovementRepository extends JpaRepository<StockMovement, UUID> {

    List<StockMovement> findByOptionIdOrderByCreatedAtDesc(UUID optionId, Limit limit);

    @Modifying
    @Query("delete from StockMovement m where m.optionId = :optionId")
    void deleteByOptionId(UUID optionId);

    boolean existsByOrderLineIdAndType(UUID orderLineId, StockMovementType type);
}
