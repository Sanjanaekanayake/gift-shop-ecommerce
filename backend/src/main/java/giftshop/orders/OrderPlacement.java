package giftshop.orders;

import giftshop.cart.BagContents;
import giftshop.cart.Bags;
import giftshop.catalog.ProductShelf;
import giftshop.common.web.ConflictException;
import giftshop.common.web.InvalidFieldException;
import giftshop.delivery.DeliveryPlanner;
import giftshop.delivery.ZoneDetails;
import giftshop.settings.ShopRules;
import giftshop.settings.StoreSettings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Turns a bag into a cash-on-delivery order, all in one transaction: prices are worked out again, the
 * delivery date and time are checked and booked, stock is taken for every line, and the order, its
 * lines, payment, delivery and first history line are saved. If any step fails, nothing is kept.
 */
@Service
class OrderPlacement {

    private static final Logger log = LoggerFactory.getLogger(OrderPlacement.class);

    /** The new (or, for a repeated request, the earlier) order and its secret link token. */
    record PlacedOrder(String orderNumber, String trackingToken, boolean repeated) {
    }

    private final CustomerOrderRepository orders;
    private final StatusChangeRepository history;
    private final Bags bags;
    private final ProductShelf shelf;
    private final DeliveryPlanner delivery;
    private final StoreSettings settings;
    private final CheckoutQuotes quotes;
    private final TrackingTokens trackingTokens;
    private final ApplicationEventPublisher events;

    OrderPlacement(CustomerOrderRepository orders, StatusChangeRepository history, Bags bags, ProductShelf shelf,
            DeliveryPlanner delivery, StoreSettings settings, CheckoutQuotes quotes, TrackingTokens trackingTokens,
            ApplicationEventPublisher events) {
        this.orders = orders;
        this.history = history;
        this.bags = bags;
        this.shelf = shelf;
        this.delivery = delivery;
        this.settings = settings;
        this.quotes = quotes;
        this.trackingTokens = trackingTokens;
        this.events = events;
    }

    /** The order already placed with this checkout key, if any (a repeated or double-clicked submit). */
    @Transactional(readOnly = true)
    Optional<PlacedOrder> findPlaced(String idempotencyKey) {
        return orders.findByIdempotencyKey(idempotencyKey)
                .map(order -> new PlacedOrder(order.getOrderNumber(), trackingTokens.tokenFor(order.getId()), true));
    }

    @Transactional
    PlacedOrder place(String bagToken, PlaceOrderRequest request, String idempotencyKey) {
        Optional<PlacedOrder> earlier = findPlaced(idempotencyKey);
        if (earlier.isPresent()) {
            return earlier.get();
        }
        ShopRules rules = settings.current();
        if (!rules.cashOnDeliveryEnabled()) {
            throw new ConflictException("We're not taking orders right now. Please try again later.");
        }
        BagContents bag = bags.contents(bagToken).filter(contents -> !contents.isEmpty())
                .orElseThrow(() -> new ConflictException("Your bag is empty. Add a gift before checking out."));
        CustomerOrder.Contacts contacts = new CustomerOrder.Contacts(
                PhoneNumbers.normalise(request.buyerPhone()).orElseThrow(() -> badPhone("buyerPhone")),
                PhoneNumbers.normalise(request.recipientPhone()).orElseThrow(() -> badPhone("recipientPhone")));

        ZoneDetails zone = delivery.book(request.zoneId(), request.deliveryDate(), request.deliveryWindow());
        Quote quote = quotes.quote(bag, zone, request.giftWrap(), rules);
        Optional<String> problem = quote.lines().stream().map(QuoteLine::problem).filter(java.util.Objects::nonNull).findFirst();
        if (problem.isPresent()) {
            throw new ConflictException(problem.get());
        }
        if (quote.lines().isEmpty()) {
            throw new ConflictException("Your bag is empty. Add a gift before checking out.");
        }
        if (request.giftWrap() && !quote.anyGiftWrappable()) {
            throw new InvalidFieldException("giftWrap", "None of these gifts can be gift wrapped.");
        }
        if (quote.grandTotal().compareTo(request.expectedTotal()) != 0) {
            throw new ConflictException("Prices or fees have changed since you opened checkout. Please check the new total and place your order again.");
        }

        UUID orderId = UUID.randomUUID();
        CustomerOrder order = CustomerOrder.place(orderId, request, contacts, zone, quote, request.giftWrap(),
                TrackingTokens.hash(trackingTokens.tokenFor(orderId)), idempotencyKey);
        orders.saveAndFlush(order);
        history.save(new StatusChange(orderId, Lifecycle.ORDER, null, OrderStatus.PLACED, null, true, null));

        // A fixed order, so two orders for the same gifts lock their stock rows in the same order and never deadlock.
        List<OrderLine> lines = order.getLines().stream().sorted(Comparator.comparing(OrderLine::getOptionId)).toList();
        for (OrderLine line : lines) {
            Optional<Integer> shortOf = shelf.takeForOrder(line.getOptionId(), line.getQuantity(), orderId, line.getId());
            if (shortOf.isPresent()) {
                int left = shortOf.get();
                throw new ConflictException(left == 0
                        ? "Sorry, " + line.getProductName() + " has just sold out. Please remove it from your bag."
                        : "Sorry, only " + left + " of " + line.getProductName() + " left now. Please lower the quantity.");
            }
        }
        bags.markOrdered(bag.bagId());
        // Needs the number the database gave the order.
        orders.flush();
        String orderNumber = orders.findById(orderId).map(CustomerOrder::getOrderNumber).orElseThrow();
        events.publishEvent(new OrderPlaced(orderId, orderNumber));
        log.info("Order {} placed: {} lines, total {}", orderNumber, lines.size(), quote.grandTotal());
        return new PlacedOrder(orderNumber, trackingTokens.tokenFor(orderId), false);
    }

    private static InvalidFieldException badPhone(String field) {
        return new InvalidFieldException(field, "Enter a Sri Lankan phone number, e.g. 077 123 4567.");
    }
}
