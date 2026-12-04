package giftshop.orders;

import giftshop.delivery.DeliveryWindow;
import giftshop.delivery.ZoneDetails;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.Generated;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A placed order (orders table). Buyer and recipient are kept apart because the gift usually goes to
 * someone else. Money, names and the delivery area are copies taken at checkout.
 *
 * <p>The order's own status lives here; the payment ({@link Payment}) and the delivery ({@link Parcel})
 * have their own statuses. {@link OrderFulfilment} decides which changes are allowed.
 */
@Entity
@Table(name = "orders")
class CustomerOrder {

    /** Chosen before saving, so the tracking token (derived from it) can be stored with the order. */
    @Id
    private UUID id;

    /** AC-10001, AC-10002, … given by the database. */
    @Generated
    @Column(name = "order_number", insertable = false, updatable = false, length = 20)
    private String orderNumber;

    @Column(name = "tracking_token_hash", nullable = false, updatable = false, length = 100)
    private String trackingTokenHash;

    @Column(name = "buyer_name", nullable = false, length = 120)
    private String buyerName;

    @Column(name = "buyer_email", nullable = false, length = 254)
    private String buyerEmail;

    @Column(name = "buyer_phone", nullable = false, length = 20)
    private String buyerPhone;

    @Column(name = "recipient_name", nullable = false, length = 120)
    private String recipientName;

    @Column(name = "recipient_phone", nullable = false, length = 20)
    private String recipientPhone;

    @Column(name = "ship_line1", nullable = false, length = 160)
    private String addressLine1;

    @Column(name = "ship_line2", length = 160)
    private String addressLine2;

    @Column(name = "ship_city", nullable = false, length = 80)
    private String city;

    @Column(name = "ship_landmark", length = 160)
    private String landmark;

    @Column(name = "zone_id")
    private UUID zoneId;

    @Column(name = "zone_name", nullable = false, length = 80)
    private String zoneName;

    @Column(name = "delivery_date", nullable = false)
    private LocalDate deliveryDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "delivery_window", length = 20)
    private DeliveryWindow deliveryWindow;

    @Column(name = "delivery_notes")
    private String deliveryNotes;

    @Column(name = "gift_wrap", nullable = false)
    private boolean giftWrap;

    @Column(name = "gift_message", length = 150)
    private String giftMessage;

    /** No prices on the packing slip (it travels with the gift). */
    @Column(name = "hide_prices", nullable = false)
    private boolean hidePrices;

    @Column(nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal subtotal;

    @Column(name = "gift_wrap_fee", nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal giftWrapFee;

    @Column(name = "delivery_fee", nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal deliveryFee;

    @Column(name = "grand_total", nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal grandTotal;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OrderStatus status;

    @Column(name = "cancel_reason")
    private String cancelReason;

    @Column(name = "idempotency_key", updatable = false, length = 80)
    private String idempotencyKey;

    @Column(name = "placed_at", nullable = false, updatable = false)
    private Instant placedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private Long version;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL)
    private List<OrderLine> lines = new ArrayList<>();

    @OneToOne(mappedBy = "order", cascade = CascadeType.ALL)
    private Payment payment;

    @OneToOne(mappedBy = "order", cascade = CascadeType.ALL)
    private Parcel parcel;

    protected CustomerOrder() {
        // for JPA
    }

    static CustomerOrder place(UUID id, PlaceOrderRequest request, Contacts contacts, ZoneDetails zone, Quote quote,
            boolean giftWrap, String trackingTokenHash, String idempotencyKey) {
        CustomerOrder order = new CustomerOrder();
        order.id = id;
        order.trackingTokenHash = trackingTokenHash;
        order.idempotencyKey = idempotencyKey;
        order.buyerName = request.buyerName().trim();
        order.buyerEmail = request.buyerEmail().trim().toLowerCase(java.util.Locale.ROOT);
        order.buyerPhone = contacts.buyerPhone();
        order.recipientName = request.recipientName().trim();
        order.recipientPhone = contacts.recipientPhone();
        order.addressLine1 = request.addressLine1().trim();
        order.addressLine2 = blankToNull(request.addressLine2());
        order.city = request.city().trim();
        order.landmark = blankToNull(request.landmark());
        order.zoneId = zone.id();
        order.zoneName = zone.name();
        order.deliveryDate = request.deliveryDate();
        order.deliveryWindow = request.deliveryWindow();
        order.deliveryNotes = blankToNull(request.deliveryNotes());
        order.giftWrap = giftWrap;
        order.giftMessage = blankToNull(request.giftMessage());
        order.hidePrices = request.hidePrices();
        order.subtotal = quote.subtotal();
        order.giftWrapFee = quote.giftWrapFee();
        order.deliveryFee = quote.deliveryFee();
        order.grandTotal = quote.grandTotal();
        order.status = OrderStatus.PLACED;
        for (QuoteLine line : quote.lines()) {
            order.lines.add(new OrderLine(order, line));
        }
        order.payment = Payment.cashOnDelivery(order, quote.grandTotal());
        order.parcel = Parcel.notArranged(order);
        return order;
    }

    /** Buyer and recipient phone numbers in one shape (0771234567), checked by {@link PhoneNumbers}. */
    record Contacts(String buyerPhone, String recipientPhone) {
    }

    void setStatus(OrderStatus status) {
        this.status = status;
    }

    void cancel(String reason) {
        this.status = OrderStatus.CANCELLED;
        this.cancelReason = blankToNull(reason);
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        placedAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    UUID getId() {
        return id;
    }

    String getOrderNumber() {
        return orderNumber;
    }

    String getTrackingTokenHash() {
        return trackingTokenHash;
    }

    String getBuyerName() {
        return buyerName;
    }

    String getBuyerEmail() {
        return buyerEmail;
    }

    String getBuyerPhone() {
        return buyerPhone;
    }

    String getRecipientName() {
        return recipientName;
    }

    String getRecipientPhone() {
        return recipientPhone;
    }

    String getAddressLine1() {
        return addressLine1;
    }

    String getAddressLine2() {
        return addressLine2;
    }

    String getCity() {
        return city;
    }

    String getLandmark() {
        return landmark;
    }

    String getZoneName() {
        return zoneName;
    }

    LocalDate getDeliveryDate() {
        return deliveryDate;
    }

    DeliveryWindow getDeliveryWindow() {
        return deliveryWindow;
    }

    String getDeliveryNotes() {
        return deliveryNotes;
    }

    boolean isGiftWrap() {
        return giftWrap;
    }

    String getGiftMessage() {
        return giftMessage;
    }

    boolean isHidePrices() {
        return hidePrices;
    }

    BigDecimal getSubtotal() {
        return subtotal;
    }

    BigDecimal getGiftWrapFee() {
        return giftWrapFee;
    }

    BigDecimal getDeliveryFee() {
        return deliveryFee;
    }

    BigDecimal getGrandTotal() {
        return grandTotal;
    }

    OrderStatus getStatus() {
        return status;
    }

    String getCancelReason() {
        return cancelReason;
    }

    Instant getPlacedAt() {
        return placedAt;
    }

    List<OrderLine> getLines() {
        return lines;
    }

    Payment getPayment() {
        return payment;
    }

    Parcel getParcel() {
        return parcel;
    }
}
