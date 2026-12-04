package giftshop.orders;

import giftshop.catalog.ProductShelf;
import giftshop.common.time.ShopTime;
import giftshop.common.web.NotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/** Reading orders: the admin list and dashboard numbers, and customers looking up their own order. */
@Service
@Transactional(readOnly = true)
class OrderQueries {

    static final int PAGE_SIZE = 25;
    /** The same answer whether the order is missing or the contact does not match, so nothing can be guessed. */
    static final String NOT_FOUND = "We couldn't find an order with those details. Check the order number and the phone number or email you used.";

    record OrderPage(List<OrderViews.AdminOrderSummary> items, int page, int size, long totalItems, int totalPages) {
    }

    /** Counts for the admin dashboard. */
    record Overview(long newOrders, long toPack, long waitingForRider, long outForDelivery, long toDeliverToday,
            long cashToFollowUp, long productsRunningLow) {
    }

    private final CustomerOrderRepository orders;
    private final OrderViews views;
    private final TrackingTokens trackingTokens;
    private final ProductShelf shelf;
    private final Clock clock;

    OrderQueries(CustomerOrderRepository orders, OrderViews views, TrackingTokens trackingTokens, ProductShelf shelf,
            Clock clock) {
        this.orders = orders;
        this.views = views;
        this.trackingTokens = trackingTokens;
        this.shelf = shelf;
        this.clock = clock;
    }

    /**
     * @param status "OPEN" (not completed or cancelled), "ALL", or one {@link OrderStatus}
     * @param search order number, name, phone or email (part of it)
     */
    OrderPage list(String status, LocalDate deliveryDate, String search, int page) {
        List<Specification<CustomerOrder>> filters = new ArrayList<>();
        if (status == null || status.isBlank() || "OPEN".equalsIgnoreCase(status)) {
            filters.add((order, query, builder) -> order.get("status").in(OrderStatus.CANCELLED, OrderStatus.COMPLETED).not());
        } else if (!"ALL".equalsIgnoreCase(status)) {
            OrderStatus wanted;
            try {
                wanted = OrderStatus.valueOf(status.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException unknown) {
                throw new giftshop.common.web.InvalidRequestException("Unknown order status: " + status);
            }
            filters.add((order, query, builder) -> builder.equal(order.get("status"), wanted));
        }
        if (deliveryDate != null) {
            filters.add((order, query, builder) -> builder.equal(order.get("deliveryDate"), deliveryDate));
        }
        if (search != null && !search.isBlank()) {
            String like = "%" + search.trim().toLowerCase(Locale.ROOT).replace("%", "").replace("_", "") + "%";
            String phone = PhoneNumbers.normalise(search).orElse(null);
            filters.add((order, query, builder) -> {
                var anyOf = new ArrayList<jakarta.persistence.criteria.Predicate>(List.of(
                        builder.like(builder.lower(order.get("orderNumber")), like),
                        builder.like(builder.lower(order.get("buyerName")), like),
                        builder.like(builder.lower(order.get("recipientName")), like),
                        builder.like(builder.lower(order.get("buyerEmail")), like)));
                if (phone != null) {
                    anyOf.add(builder.equal(order.get("buyerPhone"), phone));
                    anyOf.add(builder.equal(order.get("recipientPhone"), phone));
                }
                return builder.or(anyOf.toArray(jakarta.persistence.criteria.Predicate[]::new));
            });
        }
        Sort order = Sort.by(Sort.Order.asc("deliveryDate"), Sort.Order.desc("placedAt"));
        Page<CustomerOrder> found = orders.findAll(Specification.allOf(filters), PageRequest.of(Math.max(page, 0), PAGE_SIZE, order));
        return new OrderPage(found.getContent().stream().map(OrderViews::summary).toList(), found.getNumber(),
                found.getSize(), found.getTotalElements(), found.getTotalPages());
    }

    OrderViews.AdminOrderDetail detail(UUID id) {
        return views.detail(orders.findById(id).orElseThrow(() -> new NotFoundException("This order does not exist.")));
    }

    Overview overview() {
        LocalDate today = ShopTime.today(clock);
        return new Overview(orders.countByStatus(OrderStatus.PLACED), orders.countByStatus(OrderStatus.CONFIRMED),
                orders.countPackedWaitingForRider(), orders.countOutForDelivery(), orders.countStillToDeliverOn(today),
                orders.countCashToFollowUp(), shelf.countRunningLow());
    }

    /** From the link in the confirmation email (or the confirmation page): order number plus secret token. */
    OrderViews.CustomerOrderView byLink(String orderNumber, String token) {
        return findByNumber(orderNumber)
                .filter(order -> TrackingTokens.matches(token, order.getTrackingTokenHash()))
                .map(views::forCustomer)
                .orElseThrow(() -> new NotFoundException(NOT_FOUND));
    }

    /** From the /track form: order number plus the buyer's phone number or email. */
    OrderViews.CustomerOrderView byContact(String orderNumber, String contact) {
        return findByNumber(orderNumber)
                .filter(order -> contactMatches(order, contact))
                .map(views::forCustomer)
                .orElseThrow(() -> new NotFoundException(NOT_FOUND));
    }


    private Optional<CustomerOrder> findByNumber(String typed) {
        if (typed == null) {
            return Optional.empty();
        }
        String number = typed.trim().toUpperCase(Locale.ROOT).replace(" ", "");
        if (number.matches("\\d{5,10}")) {
            number = "AC-" + number;
        } else if (number.matches("AC\\d{5,10}")) {
            number = "AC-" + number.substring(2);
        }
        return number.length() > 20 ? Optional.empty() : orders.findByOrderNumber(number);
    }

    private static boolean contactMatches(CustomerOrder order, String contact) {
        if (contact == null || contact.isBlank()) {
            return false;
        }
        if (contact.contains("@")) {
            return order.getBuyerEmail().equalsIgnoreCase(contact.trim());
        }
        return PhoneNumbers.normalise(contact).map(order.getBuyerPhone()::equals).orElse(false);
    }
}
