package giftshop.catalog.occasion;

import giftshop.catalog.CatalogIcon;
import giftshop.catalog.CatalogIconConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** A reason to give a gift, such as "Birthday" or "Anniversary". Maps the occasions table. */
@Entity
@Table(name = "occasions")
public class Occasion {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(nullable = false, length = 100)
    private String slug;

    @Convert(converter = CatalogIconConverter.class)
    @Column(name = "icon_key", length = 60)
    private CatalogIcon icon;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Occasion() {
        // for JPA
    }

    static Occasion create(OccasionRequest details, String slug, int displayOrder) {
        Occasion occasion = new Occasion();
        occasion.applyDetails(details, slug);
        occasion.displayOrder = displayOrder;
        return occasion;
    }

    void applyDetails(OccasionRequest details, String slug) {
        this.name = details.name().trim();
        this.slug = slug;
        this.icon = details.icon();
        this.active = details.active();
    }

    void moveTo(int position) {
        this.displayOrder = position;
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

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getSlug() {
        return slug;
    }

    public CatalogIcon getIcon() {
        return icon;
    }

    public int getDisplayOrder() {
        return displayOrder;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
