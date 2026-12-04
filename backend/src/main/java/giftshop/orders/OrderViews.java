package giftshop.orders;

import giftshop.delivery.DeliveryWindow;
import giftshop.identity.AccountDirectory;
import giftshop.media.ImageUploads;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Builds what the admin app and the customer's order page show of an order. */
@Component
class OrderViews {

    /** One row of the admin order list. */
    record AdminOrderSummary(UUID id, String orderNumber, Instant placedAt, String buyerName, String recipientName,
            String zoneName, LocalDate deliveryDate, DeliveryWindow deliveryWindow, BigDecimal grandTotal,
            OrderStatus status, DeliveryStatus deliveryStatus, PaymentStatus paymentStatus, int itemCount) {
    }

    record Line(String productName, String sku, String imageUrl, BigDecimal unitPrice, int quantity, BigDecimal lineTotal) {
    }

    record HistoryEntry(Lifecycle lifecycle, String fromStatus, String toStatus, String note, boolean visibleToCustomer,
            String changedBy, Instant changedAt) {
    }

    record PaymentView(String method, BigDecimal amount, PaymentStatus status, BigDecimal collectedAmount,
            String collectedBy, Instant paidAt) {
    }

    record DeliveryView(DeliveryStatus status, String courierName, String trackingReference, String riderPhone,
            BigDecimal costToStore, int attempts, Instant dispatchedAt, Instant deliveredAt, String notes) {
    }

    /** Everything the admin order page and the packing slip need, plus which actions are possible now. */
    record AdminOrderDetail(UUID id, String orderNumber, Instant placedAt, OrderStatus status, String cancelReason,
            String buyerName, String buyerEmail, String buyerPhone, String recipientName, String recipientPhone,
            String addressLine1, String addressLine2, String city, String landmark, String zoneName,
            LocalDate deliveryDate, DeliveryWindow deliveryWindow, String deliveryWindowLabel, String deliveryNotes,
            boolean giftWrap, String giftMessage, boolean hidePrices, List<Line> lines, BigDecimal subtotal,
            BigDecimal giftWrapFee, BigDecimal deliveryFee, BigDecimal grandTotal, PaymentView payment,
            DeliveryView delivery, List<HistoryEntry> history, List<AdminAction> actions) {
    }

    enum AdminAction {
        CONFIRM, PACK, ARRANGE_COURIER, DISPATCH, MARK_DELIVERED, MARK_FAILED, MARK_RETURNED,
        CASH_COLLECTED, CASH_SETTLED, WRITE_OFF, CANCEL
    }

    record TimelineEntry(String label, Instant at) {
    }

    /** What the customer sees on /order/AC-10001 and /track: their order, without the shop's notes. */
    record CustomerOrderView(String orderNumber, Instant placedAt, String statusLabel, boolean cancelled,
            String recipientName, String addressLine1, String addressLine2, String city, String zoneName,
            LocalDate deliveryDate, String deliveryWindowLabel, boolean giftWrap, String giftMessage, List<Line> lines,
            BigDecimal subtotal, BigDecimal giftWrapFee, BigDecimal deliveryFee, BigDecimal grandTotal,
            String paymentMethod, boolean paid, List<TimelineEntry> timeline) {
    }

    private final StatusChangeRepository history;
    private final AccountDirectory accounts;

    OrderViews(StatusChangeRepository history, AccountDirectory accounts) {
        this.history = history;
        this.accounts = accounts;
    }

    static AdminOrderSummary summary(CustomerOrder order) {
        return new AdminOrderSummary(order.getId(), order.getOrderNumber(), order.getPlacedAt(), order.getBuyerName(),
                order.getRecipientName(), order.getZoneName(), order.getDeliveryDate(), order.getDeliveryWindow(),
                order.getGrandTotal(), order.getStatus(), order.getParcel().getStatus(), order.getPayment().getStatus(),
                order.getLines().stream().mapToInt(OrderLine::getQuantity).sum());
    }

    AdminOrderDetail detail(CustomerOrder order) {
        List<StatusChange> changes = history.findByOrderIdOrderByCreatedAtAsc(order.getId());
        Map<UUID, String> names = accounts.displayNames(changes.stream().map(StatusChange::getActorId)
                .filter(Objects::nonNull).distinct().toList());
        Payment payment = order.getPayment();
        Parcel parcel = order.getParcel();
        return new AdminOrderDetail(order.getId(), order.getOrderNumber(), order.getPlacedAt(), order.getStatus(),
                order.getCancelReason(), order.getBuyerName(), order.getBuyerEmail(), order.getBuyerPhone(),
                order.getRecipientName(), order.getRecipientPhone(), order.getAddressLine1(), order.getAddressLine2(),
                order.getCity(), order.getLandmark(), order.getZoneName(), order.getDeliveryDate(),
                order.getDeliveryWindow(), windowLabel(order), order.getDeliveryNotes(), order.isGiftWrap(),
                order.getGiftMessage(), order.isHidePrices(), lines(order), order.getSubtotal(), order.getGiftWrapFee(),
                order.getDeliveryFee(), order.getGrandTotal(),
                new PaymentView(payment.getMethod(), payment.getAmount(), payment.getStatus(), payment.getCollectedAmount(),
                        payment.getCollectedBy(), payment.getPaidAt()),
                new DeliveryView(parcel.getStatus(), parcel.getCourierName(), parcel.getTrackingReference(),
                        parcel.getRiderPhone(), parcel.getCostToStore(), parcel.getAttempts(), parcel.getDispatchedAt(),
                        parcel.getDeliveredAt(), parcel.getNotes()),
                changes.stream().map(change -> new HistoryEntry(change.getLifecycle(), change.getFromStatus(),
                        change.getToStatus(), change.getNote(), change.isVisibleToCustomer(),
                        change.getActorId() == null ? null : names.get(change.getActorId()), change.getCreatedAt())).toList(),
                possibleActions(order));
    }

    CustomerOrderView forCustomer(CustomerOrder order) {
        List<TimelineEntry> timeline = history.findByOrderIdOrderByCreatedAtAsc(order.getId()).stream()
                .filter(StatusChange::isVisibleToCustomer)
                .map(change -> new TimelineEntry(timelineLabel(change), change.getCreatedAt()))
                .filter(entry -> entry.label() != null)
                .toList();
        return new CustomerOrderView(order.getOrderNumber(), order.getPlacedAt(), customerStatus(order),
                order.getStatus() == OrderStatus.CANCELLED, order.getRecipientName(), order.getAddressLine1(),
                order.getAddressLine2(), order.getCity(), order.getZoneName(), order.getDeliveryDate(), windowLabel(order),
                order.isGiftWrap(), order.getGiftMessage(), lines(order), order.getSubtotal(), order.getGiftWrapFee(),
                order.getDeliveryFee(), order.getGrandTotal(), "Cash on delivery",
                order.getPayment().getStatus().isResolved(), timeline);
    }

    static List<AdminAction> possibleActions(CustomerOrder order) {
        List<AdminAction> actions = new ArrayList<>();
        OrderStatus status = order.getStatus();
        DeliveryStatus delivery = order.getParcel().getStatus();
        PaymentStatus payment = order.getPayment().getStatus();
        if (status == OrderStatus.PLACED) {
            actions.add(AdminAction.CONFIRM);
        }
        if (status == OrderStatus.CONFIRMED) {
            actions.add(AdminAction.PACK);
        }
        if (status.isOpen() && delivery != DeliveryStatus.DELIVERED && delivery != DeliveryStatus.RETURNED) {
            actions.add(AdminAction.ARRANGE_COURIER);
        }
        if (status == OrderStatus.PACKED && (delivery == DeliveryStatus.NOT_ARRANGED || delivery == DeliveryStatus.ARRANGED
                || delivery == DeliveryStatus.FAILED)) {
            actions.add(AdminAction.DISPATCH);
        }
        if (delivery == DeliveryStatus.OUT_FOR_DELIVERY) {
            actions.add(AdminAction.MARK_DELIVERED);
            actions.add(AdminAction.MARK_FAILED);
        }
        if (delivery == DeliveryStatus.FAILED) {
            actions.add(AdminAction.MARK_RETURNED);
        }
        if (delivery == DeliveryStatus.DELIVERED && payment == PaymentStatus.DISPUTED) {
            actions.add(AdminAction.CASH_COLLECTED);
            actions.add(AdminAction.WRITE_OFF);
        }
        if (payment == PaymentStatus.COLLECTED) {
            actions.add(AdminAction.CASH_SETTLED);
        }
        if (status.isOpen() && !delivery.hasLeftTheShop()) {
            actions.add(AdminAction.CANCEL);
        }
        return actions;
    }

    private static List<Line> lines(CustomerOrder order) {
        return order.getLines().stream().map(line -> new Line(line.getProductName(), line.getSku(),
                ImageUploads.publicUrl(line.getImageKey()), line.getUnitPrice(), line.getQuantity(), line.getLineTotal())).toList();
    }

    private static String windowLabel(CustomerOrder order) {
        return order.getDeliveryWindow() == null ? null : order.getDeliveryWindow().label();
    }

    static String customerStatus(CustomerOrder order) {
        if (order.getStatus() == OrderStatus.CANCELLED) {
            return "Cancelled";
        }
        return switch (order.getParcel().getStatus()) {
            case DELIVERED -> "Delivered";
            case OUT_FOR_DELIVERY -> "Out for delivery";
            case FAILED -> "We missed the recipient. We'll be in touch to arrange another time.";
            case RETURNED -> "Returned to our shop. We'll be in touch.";
            default -> switch (order.getStatus()) {
                case PACKED -> "Packed and getting ready to go";
                case CONFIRMED -> "Confirmed";
                default -> "Placed. We'll confirm it soon.";
            };
        };
    }

    private static String timelineLabel(StatusChange change) {
        return switch (change.getLifecycle()) {
            case ORDER -> switch (change.getToStatus()) {
                case "PLACED" -> "Order placed";
                case "CONFIRMED" -> "Order confirmed";
                case "PACKED" -> "Packed with care";
                case "CANCELLED" -> "Order cancelled";
                default -> null;
            };
            case DELIVERY -> switch (change.getToStatus()) {
                case "OUT_FOR_DELIVERY" -> "Out for delivery";
                case "DELIVERED" -> "Delivered";
                case "FAILED" -> "Delivery attempt missed";
                default -> null;
            };
            case PAYMENT -> null;
        };
    }
}
