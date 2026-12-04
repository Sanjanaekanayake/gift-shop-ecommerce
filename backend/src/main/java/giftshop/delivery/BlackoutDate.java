package giftshop.delivery;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;

/** A day without deliveries, e.g. a poya day or a holiday. */
@Entity
@Table(name = "delivery_blackout_dates")
class BlackoutDate {

    @Id
    @Column(name = "blackout_date")
    private LocalDate date;

    @Column(length = 120)
    private String reason;

    protected BlackoutDate() {
        // for JPA
    }

    BlackoutDate(LocalDate date, String reason) {
        this.date = date;
        this.reason = reason;
    }

    LocalDate getDate() {
        return date;
    }

    String getReason() {
        return reason;
    }
}
