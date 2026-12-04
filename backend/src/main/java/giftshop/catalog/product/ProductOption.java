package giftshop.catalog.product;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * A sellable option of a product, with its own price, SKU and stock. Maps the product_variants table.
 *
 * <p>For the MVP each product has one option named "Standard" that the admin never sees as such. Sizes
 * (e.g. teddy bears) can later become more options without changing orders or the stock ledger,
 * which already point at options.
 *
 * <p>The stock count is written only by {@link StockLedger} with a locked SQL update, never by saving
 * this entity, so a form save cannot overwrite a stock change made at the same time.
 */
@Entity
@Table(name = "product_variants")
public class ProductOption {

    static final String STANDARD_NAME = "Standard";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false, updatable = false)
    private Product product;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(nullable = false, length = 60)
    private String sku;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(name = "compare_at_price", precision = 12, scale = 2)
    private BigDecimal compareAtPrice;

    @Column(name = "stock_on_hand", nullable = false, updatable = false)
    private int stockOnHand;

    @Column(name = "low_stock_alert", nullable = false)
    private int lowStockAlert;

    @Column(name = "weight_grams")
    private Integer weightGrams;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    @Column(name = "is_default", nullable = false)
    private boolean defaultOption;

    @Column(nullable = false)
    private boolean active;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ProductOption() {
        // for JPA
    }

    static ProductOption standard(Product product, ProductRequest details, String sku) {
        ProductOption option = new ProductOption();
        option.product = product;
        option.name = STANDARD_NAME;
        option.defaultOption = true;
        option.active = true;
        option.stockOnHand = details.openingStock() == null ? 0 : details.openingStock();
        option.applyDetails(details, sku);
        return option;
    }

    void applyDetails(ProductRequest details, String sku) {
        this.sku = sku;
        this.price = details.price();
        this.compareAtPrice = details.compareAtPrice();
        this.lowStockAlert = details.lowStockAlert();
        this.weightGrams = details.weightGrams();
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

    public Product getProduct() {
        return product;
    }

    public String getName() {
        return name;
    }

    public boolean isActive() {
        return active;
    }

    public String getSku() {
        return sku;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public BigDecimal getCompareAtPrice() {
        return compareAtPrice;
    }

    /** As loaded; after a stock change in the same transaction, use the ledger line's stockAfter instead. */
    public int getStockOnHand() {
        return stockOnHand;
    }

    public int getLowStockAlert() {
        return lowStockAlert;
    }

    public Integer getWeightGrams() {
        return weightGrams;
    }
}
