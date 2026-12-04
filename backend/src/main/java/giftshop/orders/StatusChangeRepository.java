package giftshop.orders;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

interface StatusChangeRepository extends JpaRepository<StatusChange, UUID> {

    List<StatusChange> findByOrderIdOrderByCreatedAtAsc(UUID orderId);
}
