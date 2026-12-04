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

/** The money side of an order (payments). For cash on delivery: who collected how much, and when. */
@Entity
@Table(name = "payments")
class Payment {

    static final String CASH_ON_DELIVERY = "COD";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, updatable = false)
    private CustomerOrder order;

    @Column(nullable = false, updatable = false, length = 20)
    private String method;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus status;

    @Column(name = "collected_by", length = 120)
    private String collectedBy;

    @Column(name = "collected_amount", precision = 12, scale = 2)
    private BigDecimal collectedAmount;

    @Column(name = "paid_at")
    private Instant paidAt;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Payment() {
        // for JPA
    }

    static Payment cashOnDelivery(CustomerOrder order, BigDecimal amount) {
        Payment payment = new Payment();
        payment.order = order;
        payment.method = CASH_ON_DELIVERY;
        payment.amount = amount;
        payment.status = PaymentStatus.PENDING;
        return payment;
    }

    void recordCollection(BigDecimal collectedAmount, String collectedBy, Instant at) {
        this.collectedAmount = collectedAmount;
        this.collectedBy = collectedBy;
        this.paidAt = at;
    }

    void setStatus(PaymentStatus status) {
        this.status = status;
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

    String getMethod() {
        return method;
    }

    BigDecimal getAmount() {
        return amount;
    }

    PaymentStatus getStatus() {
        return status;
    }

    String getCollectedBy() {
        return collectedBy;
    }

    BigDecimal getCollectedAmount() {
        return collectedAmount;
    }

    Instant getPaidAt() {
        return paidAt;
    }
}
