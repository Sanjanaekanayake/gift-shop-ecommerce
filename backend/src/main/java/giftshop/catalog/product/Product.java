package giftshop.catalog.product;

import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Something the shop sells, e.g. "Assorted Praline Box". Maps the products table.
 *
 * <p>Price, SKU and stock live on its {@link ProductOption}. For the MVP every product has exactly one
 * option ("Standard"), so the admin and the shop show a single price and stock count.
 */
@Entity
@Table(name = "products")
public class Product {

    public static final int MAX_IMAGES = 8;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 160)
    private String name;

    @Column(nullable = false, length = 180)
    private String slug;

    @Column(name = "short_description", length = 200)
    private String shortDescription;

    @Column(columnDefinition = "text")
    private String description;

    @Column(length = 80)
    private String brand;

    @Column(name = "tag_label", length = 30)
    private String tagLabel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ProductStatus status;

    @Column(nullable = false)
    private boolean featured;

    @Column(name = "gift_wrappable", nullable = false)
    private boolean giftWrappable;

    @Column(nullable = false)
    private boolean perishable;

    @ElementCollection
    @CollectionTable(name = "product_categories", joinColumns = @JoinColumn(name = "product_id"))
    @Column(name = "category_id", nullable = false)
    private Set<UUID> categoryIds = new HashSet<>();

    @ElementCollection
    @CollectionTable(name = "product_occasions", joinColumns = @JoinColumn(name = "product_id"))
    @Column(name = "occasion_id", nullable = false)
    private Set<UUID> occasionIds = new HashSet<>();

    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ProductOption> options = new ArrayList<>();

    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("displayOrder ASC, createdAt ASC")
    private List<ProductImage> images = new ArrayList<>();

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Product() {
        // for JPA
    }

    static Product create(ProductRequest details, String slug, String sku) {
        Product product = new Product();
        product.applyDetails(details, slug);
        product.options.add(ProductOption.standard(product, details, sku));
        return product;
    }

    /** Copies everything the admin edits except the stock count, which only changes through the stock ledger. */
    void applyDetails(ProductRequest details, String slug) {
        this.name = details.name().trim();
        this.slug = slug;
        this.shortDescription = blankToNull(details.shortDescription());
        this.description = blankToNull(details.description());
        this.brand = blankToNull(details.brand());
        this.tagLabel = blankToNull(details.tagLabel());
        this.status = details.status();
        this.featured = details.featured();
        this.giftWrappable = details.giftWrappable();
        this.perishable = details.perishable();
        replaceAll(this.categoryIds, details.categoryIds());
        replaceAll(this.occasionIds, details.occasionIds());
    }

    void applyOptionDetails(ProductRequest details, String sku) {
        standardOption().applyDetails(details, sku);
    }

    ProductImage addImage(String objectKey) {
        int nextPosition = images.stream().mapToInt(ProductImage::getDisplayOrder).max().orElse(-1) + 1;
        ProductImage image = new ProductImage(this, objectKey, nextPosition);
        images.add(image);
        return image;
    }

    Optional<ProductImage> findImage(UUID imageId) {
        return images.stream().filter(image -> image.getId().equals(imageId)).findFirst();
    }

    void removeImage(ProductImage image) {
        images.remove(image);
    }

    /** Puts the images in the given order; the first one is the main picture. */
    void arrangeImages(List<UUID> orderedIds) {
        for (int position = 0; position < orderedIds.size(); position++) {
            UUID imageId = orderedIds.get(position);
            int displayOrder = position;
            findImage(imageId).ifPresent(image -> image.moveTo(displayOrder));
        }
        images.sort((first, second) -> Integer.compare(first.getDisplayOrder(), second.getDisplayOrder()));
    }

    private static void replaceAll(Set<UUID> target, Collection<UUID> values) {
        target.retainAll(values);
        target.addAll(values);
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

    /** The single sellable option every product has for the MVP. */
    public ProductOption standardOption() {
        return options.getFirst();
    }

    /** The main picture's storage key, or null when the product has no pictures. */
    public String mainImageKey() {
        return images.isEmpty() ? null : images.getFirst().getObjectKey();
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

    public String getShortDescription() {
        return shortDescription;
    }

    public String getDescription() {
        return description;
    }

    public String getBrand() {
        return brand;
    }

    public String getTagLabel() {
        return tagLabel;
    }

    public ProductStatus getStatus() {
        return status;
    }

    public boolean isFeatured() {
        return featured;
    }

    public boolean isGiftWrappable() {
        return giftWrappable;
    }

    public boolean isPerishable() {
        return perishable;
    }

    public Set<UUID> getCategoryIds() {
        return Set.copyOf(categoryIds);
    }

    public Set<UUID> getOccasionIds() {
        return Set.copyOf(occasionIds);
    }

    public List<ProductImage> getImages() {
        return List.copyOf(images);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
