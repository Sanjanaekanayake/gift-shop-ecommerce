package giftshop.catalog.product;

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

/**
 * One line of the stock ledger (inventory_transactions): how much the stock of an option changed,
 * why, by whom, and the count afterwards. Lines are only ever added, never changed.
 */
@Entity
@Table(name = "inventory_transactions")
public class StockMovement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "variant_id", nullable = false, updatable = false)
    private UUID optionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "movement", nullable = false, updatable = false, length = 20)
    private StockMovementType type;

    /** Positive adds stock, negative removes it. */
    @Column(nullable = false, updatable = false)
    private int quantity;

    @Column(name = "stock_after", nullable = false, updatable = false)
    private int stockAfter;

    @Column(updatable = false)
    private String reason;

    @Column(name = "actor_id", updatable = false)
    private UUID actorId;

    /** Set for SALE and CANCEL_RETURN lines: the order (and its line) that moved the stock. */
    @Column(name = "order_id", updatable = false)
    private UUID orderId;

    @Column(name = "order_item_id", updatable = false)
    private UUID orderLineId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected StockMovement() {
        // for JPA
    }

    StockMovement(UUID optionId, StockMovementType type, int quantity, int stockAfter, String reason, UUID actorId) {
        this.optionId = optionId;
        this.type = type;
        this.quantity = quantity;
        this.stockAfter = stockAfter;
        this.reason = reason;
        this.actorId = actorId;
    }

    static StockMovement forOrder(UUID optionId, StockMovementType type, int quantity, int stockAfter, String reason,
            UUID actorId, UUID orderId, UUID orderLineId) {
        StockMovement movement = new StockMovement(optionId, type, quantity, stockAfter, reason, actorId);
        movement.orderId = orderId;
        movement.orderLineId = orderLineId;
        return movement;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public StockMovementType getType() {
        return type;
    }

    public int getQuantity() {
        return quantity;
    }

    public int getStockAfter() {
        return stockAfter;
    }

    public String getReason() {
        return reason;
    }

    public UUID getActorId() {
        return actorId;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
