package giftshop.delivery;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

interface BlackoutDateRepository extends JpaRepository<BlackoutDate, LocalDate> {

    List<BlackoutDate> findByDateGreaterThanEqualOrderByDateAsc(LocalDate from);

    List<BlackoutDate> findByDateBetween(LocalDate from, LocalDate to);
}
