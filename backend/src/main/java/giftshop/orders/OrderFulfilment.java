package giftshop.orders;

import giftshop.catalog.ProductShelf;
import giftshop.common.web.ConflictException;
import giftshop.common.web.InvalidFieldException;
import giftshop.common.web.NotFoundException;
import giftshop.delivery.DeliveryPlanner;
import giftshop.identity.AccountDirectory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * What the admin does with an order, and the rules for it. Order, payment and delivery each have their
 * own status; every change is checked here, written to the history with who made it, and repeating an
 * action that is already done changes nothing (so a double click or a retry is harmless).
 */
@Service
@Transactional
class OrderFulfilment {

    private static final Logger log = LoggerFactory.getLogger(OrderFulfilment.class);

    record CourierDetails(String courierName, String trackingReference, String riderPhone, BigDecimal costToStore,
            String notes) {
    }

    private final CustomerOrderRepository orders;
    private final StatusChangeRepository history;
    private final ProductShelf shelf;
    private final DeliveryPlanner delivery;
    private final AccountDirectory accounts;
    private final ApplicationEventPublisher events;

    OrderFulfilment(CustomerOrderRepository orders, StatusChangeRepository history, ProductShelf shelf,
            DeliveryPlanner delivery, AccountDirectory accounts, ApplicationEventPublisher events) {
        this.orders = orders;
        this.history = history;
        this.shelf = shelf;
        this.delivery = delivery;
        this.accounts = accounts;
        this.events = events;
    }

    CustomerOrder confirm(UUID orderId) {
        CustomerOrder order = get(orderId);
        if (order.getStatus() == OrderStatus.CONFIRMED) {
            return order;
        }
        requireOrderStatus(order, OrderStatus.PLACED, "Only new orders can be confirmed.");
        changeOrder(order, OrderStatus.CONFIRMED, null);
        events.publishEvent(new OrderProgressed(order.getId(), order.getOrderNumber(), OrderProgressed.Milestone.CONFIRMED));
        return order;
    }

    CustomerOrder pack(UUID orderId) {
        CustomerOrder order = get(orderId);
        if (order.getStatus() == OrderStatus.PACKED) {
            return order;
        }
        requireOrderStatus(order, OrderStatus.CONFIRMED, "Confirm the order before packing it.");
        changeOrder(order, OrderStatus.PACKED, null);
        return order;
    }

    /** Saves who delivers it; the first time, the delivery becomes "arranged". */
    CustomerOrder arrangeCourier(UUID orderId, CourierDetails details) {
        CustomerOrder order = get(orderId);
        requireOpen(order);
        Parcel parcel = order.getParcel();
        if (parcel.getStatus() == DeliveryStatus.DELIVERED || parcel.getStatus() == DeliveryStatus.RETURNED) {
            throw new ConflictException("This delivery is finished, so its courier details can no longer change.");
        }
        String riderPhone = null;
        if (details.riderPhone() != null && !details.riderPhone().isBlank()) {
            riderPhone = PhoneNumbers.normalise(details.riderPhone())
                    .orElseThrow(() -> new InvalidFieldException("riderPhone", "Enter a Sri Lankan phone number, e.g. 077 123 4567."));
        }
        parcel.arrange(trimmed(details.courierName()), trimmed(details.trackingReference()), riderPhone,
                details.costToStore(), trimmed(details.notes()));
        if (parcel.getStatus() == DeliveryStatus.NOT_ARRANGED) {
            changeDelivery(order, DeliveryStatus.ARRANGED, trimmed(details.courierName()), false);
            parcel.setStatus(DeliveryStatus.ARRANGED);
        }
        return order;
    }

    CustomerOrder dispatch(UUID orderId) {
        CustomerOrder order = get(orderId);
        Parcel parcel = order.getParcel();
        if (parcel.getStatus() == DeliveryStatus.OUT_FOR_DELIVERY) {
            return order;
        }
        requireOrderStatus(order, OrderStatus.PACKED, "Pack the order before sending it out.");
        if (parcel.getStatus() == DeliveryStatus.DELIVERED || parcel.getStatus() == DeliveryStatus.RETURNED) {
            throw new ConflictException("This delivery is already finished.");
        }
        changeDelivery(order, DeliveryStatus.OUT_FOR_DELIVERY, parcel.getAttempts() > 0 ? "Another attempt" : null, true);
        parcel.dispatch(Instant.now());
        events.publishEvent(new OrderProgressed(order.getId(), order.getOrderNumber(), OrderProgressed.Milestone.OUT_FOR_DELIVERY));
        return order;
    }

    /**
     * The gift reached the recipient. For cash on delivery the admin says whether the cash was collected:
     * if yes the payment is COLLECTED and the order COMPLETED; if not, the payment is DISPUTED until sorted out.
     */
    CustomerOrder markDelivered(UUID orderId, boolean cashCollected, BigDecimal amountCollected, String collectedBy,
            String note) {
        CustomerOrder order = get(orderId);
        Parcel parcel = order.getParcel();
        if (parcel.getStatus() == DeliveryStatus.DELIVERED) {
            return order;
        }
        if (parcel.getStatus() != DeliveryStatus.OUT_FOR_DELIVERY) {
            throw new ConflictException("Send the order out for delivery first.");
        }
        Payment payment = order.getPayment();
        if (cashCollected) {
            requireCollectedAmount(amountCollected, payment.getAmount());
        }
        changeDelivery(order, DeliveryStatus.DELIVERED, note, true);
        parcel.markDelivered(Instant.now());
        if (payment.getStatus() == PaymentStatus.PENDING) {
            if (cashCollected) {
                payment.recordCollection(amountCollected, trimmed(collectedBy), Instant.now());
                changePayment(order, PaymentStatus.COLLECTED, collectedBy == null ? null : "Collected by " + collectedBy.trim());
            } else {
                changePayment(order, PaymentStatus.DISPUTED, note == null || note.isBlank() ? "Delivered without payment" : note);
            }
        }
        completeIfSettled(order);
        events.publishEvent(new OrderProgressed(order.getId(), order.getOrderNumber(), OrderProgressed.Milestone.DELIVERED));
        return order;
    }

    CustomerOrder markDeliveryFailed(UUID orderId, String note) {
        CustomerOrder order = get(orderId);
        Parcel parcel = order.getParcel();
        if (parcel.getStatus() == DeliveryStatus.FAILED) {
            return order;
        }
        if (parcel.getStatus() != DeliveryStatus.OUT_FOR_DELIVERY) {
            throw new ConflictException("Only a delivery that is on its way can fail.");
        }
        if (note == null || note.isBlank()) {
            throw new InvalidFieldException("note", "Say what happened, e.g. \"Nobody at home\".");
        }
        changeDelivery(order, DeliveryStatus.FAILED, note, true);
        parcel.setStatus(DeliveryStatus.FAILED);
        events.publishEvent(new OrderProgressed(order.getId(), order.getOrderNumber(), OrderProgressed.Milestone.DELIVERY_FAILED));
        return order;
    }

    CustomerOrder markReturned(UUID orderId, String note) {
        CustomerOrder order = get(orderId);
        Parcel parcel = order.getParcel();
        if (parcel.getStatus() == DeliveryStatus.RETURNED) {
            return order;
        }
        if (parcel.getStatus() != DeliveryStatus.FAILED) {
            throw new ConflictException("Only a failed delivery can come back to the shop.");
        }
        changeDelivery(order, DeliveryStatus.RETURNED, note, false);
        parcel.setStatus(DeliveryStatus.RETURNED);
        return order;
    }

    /** Cash collected after a disputed delivery, cash handed over to the shop, or a debt given up on. */
    CustomerOrder changePayment(UUID orderId, PaymentStatus target, BigDecimal amountCollected, String collectedBy,
            String note) {
        CustomerOrder order = get(orderId);
        Payment payment = order.getPayment();
        if (payment.getStatus() == target) {
            return order;
        }
        PaymentStatus current = payment.getStatus();
        switch (target) {
            case COLLECTED -> {
                if (current != PaymentStatus.PENDING && current != PaymentStatus.DISPUTED) {
                    throw new ConflictException("The cash for this order is already recorded.");
                }
                if (order.getParcel().getStatus() != DeliveryStatus.DELIVERED) {
                    throw new ConflictException("Cash is collected when the gift is delivered. Mark it delivered instead.");
                }
                requireCollectedAmount(amountCollected, payment.getAmount());
                payment.recordCollection(amountCollected, trimmed(collectedBy), Instant.now());
            }
            case SETTLED -> {
                if (current != PaymentStatus.COLLECTED) {
                    throw new ConflictException("Only collected cash can be handed over to the shop.");
                }
            }
            case WRITTEN_OFF -> {
                if (current != PaymentStatus.DISPUTED) {
                    throw new ConflictException("Only an unpaid delivered order can be written off.");
                }
                if (note == null || note.isBlank()) {
                    throw new InvalidFieldException("note", "Say why the money will not be collected.");
                }
            }
            default -> throw new InvalidFieldException("status", "This payment change is not possible here.");
        }
        changePayment(order, target, note);
        completeIfSettled(order);
        return order;
    }

    /** Cancels an order that has not left the shop. Its stock goes back on the shelf (once) and its delivery place is freed. */
    CustomerOrder cancel(UUID orderId, String reason) {
        CustomerOrder order = get(orderId);
        if (order.getStatus() == OrderStatus.CANCELLED) {
            return order;
        }
        requireOpen(order);
        if (order.getParcel().getStatus().hasLeftTheShop()) {
            throw new ConflictException("The gift is already out for delivery or delivered, so the order cannot be cancelled.");
        }
        if (reason == null || reason.isBlank()) {
            throw new InvalidFieldException("reason", "Say why the order is cancelled.");
        }
        UUID actor = accounts.signedInAccountId().orElse(null);
        for (OrderLine line : order.getLines()) {
            shelf.returnFromCancelledOrder(line.getOptionId(), line.getQuantity(), order.getId(), line.getId(), actor);
        }
        delivery.release(order.getDeliveryDate(), order.getDeliveryWindow());
        OrderStatus from = order.getStatus();
        order.cancel(reason);
        history.save(new StatusChange(order.getId(), Lifecycle.ORDER, from, OrderStatus.CANCELLED, reason, true, actor));
        if (order.getPayment().getStatus() == PaymentStatus.PENDING) {
            changePayment(order, PaymentStatus.CANCELLED, null);
        }
        events.publishEvent(new OrderProgressed(order.getId(), order.getOrderNumber(), OrderProgressed.Milestone.CANCELLED));
        log.info("Order {} cancelled", order.getOrderNumber());
        return order;
    }

    private CustomerOrder get(UUID orderId) {
        return orders.findById(orderId).orElseThrow(() -> new NotFoundException("This order does not exist."));
    }

    private void completeIfSettled(CustomerOrder order) {
        if (order.getStatus().isOpen() && order.getParcel().getStatus() == DeliveryStatus.DELIVERED
                && order.getPayment().getStatus().isResolved()) {
            changeOrder(order, OrderStatus.COMPLETED, null);
        }
    }

    private void changeOrder(CustomerOrder order, OrderStatus to, String note) {
        // Customers already see "Delivered"; "completed" (delivered and paid) is for the shop.
        history.save(new StatusChange(order.getId(), Lifecycle.ORDER, order.getStatus(), to, note,
                to != OrderStatus.COMPLETED, actor()));
        order.setStatus(to);
        log.info("Order {} is now {}", order.getOrderNumber(), to);
    }

    private void changeDelivery(CustomerOrder order, DeliveryStatus to, String note, boolean visibleToCustomer) {
        history.save(new StatusChange(order.getId(), Lifecycle.DELIVERY, order.getParcel().getStatus(), to, note,
                visibleToCustomer, actor()));
        log.info("Order {} delivery is now {}", order.getOrderNumber(), to);
    }

    private void changePayment(CustomerOrder order, PaymentStatus to, String note) {
        history.save(new StatusChange(order.getId(), Lifecycle.PAYMENT, order.getPayment().getStatus(), to, note, false, actor()));
        order.getPayment().setStatus(to);
        log.info("Order {} payment is now {}", order.getOrderNumber(), to);
    }

    private UUID actor() {
        return accounts.signedInAccountId().orElse(null);
    }

    private static void requireOrderStatus(CustomerOrder order, OrderStatus expected, String message) {
        if (order.getStatus() != expected) {
            throw new ConflictException(order.getStatus() == OrderStatus.CANCELLED ? "This order was cancelled." : message);
        }
    }

    private static void requireOpen(CustomerOrder order) {
        if (!order.getStatus().isOpen()) {
            throw new ConflictException(order.getStatus() == OrderStatus.CANCELLED
                    ? "This order was cancelled." : "This order is already completed.");
        }
    }

    private static void requireCollectedAmount(BigDecimal amount, BigDecimal due) {
        if (amount == null || amount.signum() <= 0) {
            throw new InvalidFieldException("amountCollected", "Enter how much cash was collected.");
        }
        if (amount.compareTo(due) < 0) {
            throw new InvalidFieldException("amountCollected",
                    "That is less than the Rs. " + due + " due. Record the delivery as unpaid and sort it out later.");
        }
    }

    private static String trimmed(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
