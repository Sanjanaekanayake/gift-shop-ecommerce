package giftshop.identity;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {

    /** Matches the lower(email) unique index. */
    Optional<UserAccount> findByEmailIgnoreCase(String email);

    boolean existsByRole(UserRole role);
}
