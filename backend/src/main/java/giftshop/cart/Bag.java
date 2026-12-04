package giftshop.cart;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * A shopper's bag (carts table). Guests are recognised by a random cookie; only its hash is stored,
 * so the database alone cannot be used to open someone's bag.
 */
@Entity
@Table(name = "carts")
class Bag {

    enum Status { ACTIVE, CONVERTED, MERGED, ABANDONED }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "guest_token_hash", length = 100)
    private String guestTokenHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status;

    @OneToMany(mappedBy = "bag", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("addedAt ASC")
    private List<BagLine> lines = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Bag() {
        // for JPA
    }

    static Bag forGuest(String tokenHash) {
        Bag bag = new Bag();
        bag.guestTokenHash = tokenHash;
        bag.status = Status.ACTIVE;
        return bag;
    }

    Optional<BagLine> lineFor(UUID optionId) {
        return lines.stream().filter(line -> line.getOptionId().equals(optionId)).findFirst();
    }

    Optional<BagLine> line(UUID lineId) {
        return lines.stream().filter(line -> line.getId().equals(lineId)).findFirst();
    }

    void add(UUID optionId, int quantity) {
        lineFor(optionId).ifPresentOrElse(
                line -> line.setQuantity(line.getQuantity() + quantity),
                () -> lines.add(new BagLine(this, optionId, quantity)));
        touch();
    }

    void remove(BagLine line) {
        lines.remove(line);
        touch();
    }

    void markOrdered() {
        status = Status.CONVERTED;
        touch();
    }

    /** Changes to lines alone do not update the bag row, so the "last used" time is set by hand. */
    void touch() {
        updatedAt = Instant.now();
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

    Status getStatus() {
        return status;
    }

    List<BagLine> getLines() {
        return lines;
    }
}
