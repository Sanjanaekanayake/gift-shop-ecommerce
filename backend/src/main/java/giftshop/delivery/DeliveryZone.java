package giftshop.delivery;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** An area the shop delivers to, e.g. "Colombo 7", with its fee and how many days ahead it needs. */
@Entity
@Table(name = "delivery_zones")
class DeliveryZone {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal fee;

    @Column(name = "lead_time_days", nullable = false)
    private short leadTimeDays;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected DeliveryZone() {
        // for JPA
    }

    static DeliveryZone create(DeliveryZoneRequest request, int displayOrder) {
        DeliveryZone zone = new DeliveryZone();
        zone.displayOrder = displayOrder;
        zone.applyDetails(request);
        return zone;
    }

    void applyDetails(DeliveryZoneRequest request) {
        this.name = request.name().trim();
        this.fee = request.fee();
        this.leadTimeDays = request.leadTimeDays().shortValue();
        this.active = request.active();
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    UUID getId() {
        return id;
    }

    String getName() {
        return name;
    }

    BigDecimal getFee() {
        return fee;
    }

    int getLeadTimeDays() {
        return leadTimeDays;
    }

    int getDisplayOrder() {
        return displayOrder;
    }

    boolean isActive() {
        return active;
    }
}
