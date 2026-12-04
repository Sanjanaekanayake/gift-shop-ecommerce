package giftshop.orders;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** One line of an order's history (order_status_history): which status changed, from what to what, by whom. */
@Entity
@Table(name = "order_status_history")
class StatusChange {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "order_id", nullable = false, updatable = false)
    private UUID orderId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 10)
    private Lifecycle lifecycle;

    @Column(name = "from_status", updatable = false, length = 30)
    private String fromStatus;

    @Column(name = "to_status", nullable = false, updatable = false, length = 30)
    private String toStatus;

    @Column(updatable = false)
    private String note;

    /** Shown on the customer's tracking page. */
    @Column(name = "visible_to_customer", nullable = false, updatable = false)
    private boolean visibleToCustomer;

    @Column(name = "actor_id", updatable = false)
    private UUID actorId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected StatusChange() {
        // for JPA
    }

    StatusChange(UUID orderId, Lifecycle lifecycle, Enum<?> from, Enum<?> to, String note, boolean visibleToCustomer,
            UUID actorId) {
        this.orderId = orderId;
        this.lifecycle = lifecycle;
        this.fromStatus = from == null ? null : from.name();
        this.toStatus = to.name();
        this.note = note == null || note.isBlank() ? null : note.trim();
        this.visibleToCustomer = visibleToCustomer;
        this.actorId = actorId;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    Lifecycle getLifecycle() {
        return lifecycle;
    }

    String getFromStatus() {
        return fromStatus;
    }

    String getToStatus() {
        return toStatus;
    }

    String getNote() {
        return note;
    }

    boolean isVisibleToCustomer() {
        return visibleToCustomer;
    }

    UUID getActorId() {
        return actorId;
    }

    Instant getCreatedAt() {
        return createdAt;
    }
}
