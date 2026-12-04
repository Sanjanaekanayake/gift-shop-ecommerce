package giftshop.orders;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * One product in an order (order_items). Name, SKU, picture and price are copied at the moment of
 * ordering, so later catalogue changes never change what the customer bought.
 */
@Entity
@Table(name = "order_items")
class OrderLine {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, updatable = false)
    private CustomerOrder order;

    @Column(name = "product_id", updatable = false)
    private UUID productId;

    @Column(name = "variant_id", updatable = false)
    private UUID optionId;

    @Column(name = "product_name", nullable = false, updatable = false, length = 160)
    private String productName;

    @Column(name = "variant_name", nullable = false, updatable = false, length = 80)
    private String optionName;

    @Column(nullable = false, updatable = false, length = 60)
    private String sku;

    @Column(name = "image_key", updatable = false)
    private String imageKey;

    @Column(name = "unit_price", nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;

    @Column(nullable = false, updatable = false)
    private int quantity;

    @Column(name = "line_total", nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal lineTotal;

    protected OrderLine() {
        // for JPA
    }

    OrderLine(CustomerOrder order, QuoteLine line) {
        this.order = order;
        this.productId = line.product().productId();
        this.optionId = line.product().optionId();
        this.productName = line.product().name();
        this.optionName = line.product().optionName();
        this.sku = line.product().sku();
        this.imageKey = line.product().imageKey();
        this.unitPrice = line.product().price();
        this.quantity = line.quantity();
        this.lineTotal = line.lineTotal();
    }

    UUID getId() {
        return id;
    }

    UUID getOptionId() {
        return optionId;
    }

    String getProductName() {
        return productName;
    }

    String getSku() {
        return sku;
    }

    String getImageKey() {
        return imageKey;
    }

    BigDecimal getUnitPrice() {
        return unitPrice;
    }

    int getQuantity() {
        return quantity;
    }

    BigDecimal getLineTotal() {
        return lineTotal;
    }
}
