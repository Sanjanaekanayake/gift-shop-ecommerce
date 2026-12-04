package giftshop.cart;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

interface BagRepository extends JpaRepository<Bag, UUID> {

    Optional<Bag> findByGuestTokenHashAndStatus(String guestTokenHash, Bag.Status status);

    /** Removes bags nobody has touched since the given time (their lines go with them). */
    @Modifying
    @Query(nativeQuery = true, value = "delete from carts where updated_at < :before")
    int deleteUnusedSince(Instant before);
}
