package giftshop.orders;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** The delivery of one order (deliveries table): courier, rider, attempts and where the parcel is. */
@Entity
@Table(name = "deliveries")
class Parcel {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, updatable = false)
    private CustomerOrder order;

    @Column(name = "courier_name", length = 80)
    private String courierName;

    @Column(name = "tracking_ref", length = 80)
    private String trackingReference;

    @Column(name = "rider_phone", length = 20)
    private String riderPhone;

    @Column(name = "cost_to_store", precision = 12, scale = 2)
    private BigDecimal costToStore;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DeliveryStatus status;

    @Column(nullable = false)
    private short attempts;

    @Column(name = "dispatched_at")
    private Instant dispatchedAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(length = 255)
    private String notes;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Parcel() {
        // for JPA
    }

    static Parcel notArranged(CustomerOrder order) {
        Parcel parcel = new Parcel();
        parcel.order = order;
        parcel.status = DeliveryStatus.NOT_ARRANGED;
        return parcel;
    }

    void arrange(String courierName, String trackingReference, String riderPhone, BigDecimal costToStore, String notes) {
        this.courierName = courierName;
        this.trackingReference = trackingReference;
        this.riderPhone = riderPhone;
        this.costToStore = costToStore;
        this.notes = notes;
    }

    void dispatch(Instant at) {
        status = DeliveryStatus.OUT_FOR_DELIVERY;
        attempts++;
        dispatchedAt = at;
    }

    void setStatus(DeliveryStatus status) {
        this.status = status;
    }

    void markDelivered(Instant at) {
        status = DeliveryStatus.DELIVERED;
        deliveredAt = at;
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

    String getCourierName() {
        return courierName;
    }

    String getTrackingReference() {
        return trackingReference;
    }

    String getRiderPhone() {
        return riderPhone;
    }

    BigDecimal getCostToStore() {
        return costToStore;
    }

    DeliveryStatus getStatus() {
        return status;
    }

    int getAttempts() {
        return attempts;
    }

    Instant getDispatchedAt() {
        return dispatchedAt;
    }

    Instant getDeliveredAt() {
        return deliveredAt;
    }

    String getNotes() {
        return notes;
    }
}
