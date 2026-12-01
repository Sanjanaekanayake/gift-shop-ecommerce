package giftshop.catalog.category;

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

/** A shop section such as "Chocolates" or "Gift boxes". Maps the categories table (sub-categories are not used yet). */
@Entity
@Table(name = "categories")
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(nullable = false, length = 100)
    private String slug;

    @Column(length = 120)
    private String tagline;

    @Column(columnDefinition = "text")
    private String description;

    @Column(name = "image_key")
    private String imageKey;

    @Convert(converter = CatalogIconConverter.class)
    @Column(name = "icon_key", length = 60)
    private CatalogIcon icon;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    @Column(name = "show_on_homepage", nullable = false)
    private boolean showOnHomepage;

    @Column(name = "show_in_menu", nullable = false)
    private boolean showInMenu;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Category() {
        // for JPA
    }

    static Category create(CategoryRequest details, String slug, int displayOrder) {
        Category category = new Category();
        category.applyDetails(details, slug);
        category.displayOrder = displayOrder;
        return category;
    }

    void applyDetails(CategoryRequest details, String slug) {
        this.name = details.name().trim();
        this.slug = slug;
        this.tagline = blankToNull(details.tagline());
        this.description = blankToNull(details.description());
        this.icon = details.icon();
        this.showOnHomepage = details.showOnHomepage();
        this.showInMenu = details.showInMenu();
        this.active = details.active();
    }

    void moveTo(int position) {
        this.displayOrder = position;
    }

    /** Sets the new image and returns the key of the one it replaces (or null). */
    String replaceImage(String newImageKey) {
        String previous = this.imageKey;
        this.imageKey = newImageKey;
        return previous;
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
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

    public String getTagline() {
        return tagline;
    }

    public String getDescription() {
        return description;
    }

    public String getImageKey() {
        return imageKey;
    }

    public CatalogIcon getIcon() {
        return icon;
    }

    public int getDisplayOrder() {
        return displayOrder;
    }

    public boolean isShowOnHomepage() {
        return showOnHomepage;
    }

    public boolean isShowInMenu() {
        return showInMenu;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
