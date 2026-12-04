package giftshop.cart;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** One product in a bag (cart_items) and how many. Prices are never stored here; they are read when shown. */
@Entity
@Table(name = "cart_items")
class BagLine {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cart_id", nullable = false, updatable = false)
    private Bag bag;

    /** The product option (product_variants) in the bag. */
    @Column(name = "variant_id", nullable = false, updatable = false)
    private UUID optionId;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "added_at", nullable = false, updatable = false)
    private Instant addedAt;

    protected BagLine() {
        // for JPA
    }

    BagLine(Bag bag, UUID optionId, int quantity) {
        this.bag = bag;
        this.optionId = optionId;
        this.quantity = quantity;
    }

    @PrePersist
    void onCreate() {
        addedAt = Instant.now();
    }

    UUID getId() {
        return id;
    }

    UUID getOptionId() {
        return optionId;
    }

    int getQuantity() {
        return quantity;
    }

    void setQuantity(int quantity) {
        this.quantity = quantity;
    }
}
