package giftshop.orders;

import giftshop.cart.BagContents;
import giftshop.cart.Bags;
import giftshop.common.web.InvalidRequestException;
import giftshop.common.web.RequestRateLimiter;
import giftshop.media.ImageUploads;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

/** Checkout for shoppers (quote, place order) and looking up an order afterwards. */
@RestController
class CheckoutController {

    static final String IDEMPOTENCY_HEADER = "Idempotency-Key";
    private static final int LOOKUPS_PER_MINUTE = 10;

    record QuoteRequest(UUID zoneId, boolean giftWrap) {
    }

    record QuoteResponse(List<Line> lines, BigDecimal subtotal, BigDecimal giftWrapFee, BigDecimal deliveryFee,
            BigDecimal grandTotal, boolean freeDelivery, BigDecimal freeDeliveryThreshold, boolean canGiftWrap,
            boolean readyToOrder) {

        record Line(String slug, String name, String imageUrl, BigDecimal price, int quantity, BigDecimal lineTotal,
                boolean giftWrappable, String problem) {
        }

        static QuoteResponse from(Quote quote) {
            return new QuoteResponse(quote.lines().stream().map(line -> new Line(line.product().slug(), line.product().name(),
                    ImageUploads.publicUrl(line.product().imageKey()), line.product().price(), line.quantity(),
                    line.lineTotal(), line.product().giftWrappable(), line.problem())).toList(),
                    quote.subtotal(), quote.giftWrapFee(), quote.deliveryFee(), quote.grandTotal(), quote.freeDelivery(),
                    quote.freeDeliveryThreshold(), quote.anyGiftWrappable(), !quote.lines().isEmpty() && !quote.hasProblems());
        }
    }

    record PlacedOrderResponse(String orderNumber, String trackingToken) {
    }

    record TrackRequest(
            @NotBlank(message = "Enter your order number.") @Size(max = 30) String orderNumber,
            @NotBlank(message = "Enter the phone number or email you ordered with.") @Size(max = 254) String contact) {
    }

    private final Bags bags;
    private final CheckoutQuotes quotes;
    private final OrderPlacement placement;
    private final OrderQueries queries;
    private final RequestRateLimiter rateLimiter;
    private final int ordersPerTenMinutes;

    CheckoutController(Bags bags, CheckoutQuotes quotes, OrderPlacement placement, OrderQueries queries,
            RequestRateLimiter rateLimiter,
            @Value("${giftshop.orders.max-orders-per-client:10}") int ordersPerTenMinutes) {
        this.bags = bags;
        this.quotes = quotes;
        this.placement = placement;
        this.queries = queries;
        this.rateLimiter = rateLimiter;
        this.ordersPerTenMinutes = ordersPerTenMinutes;
    }

    @PostMapping("/api/v1/checkout/quote")
    QuoteResponse quote(@CookieValue(name = Bags.COOKIE, required = false) String bagToken,
            @RequestBody QuoteRequest request) {
        BagContents bag = bags.contents(bagToken).orElse(new BagContents(null, List.of()));
        return QuoteResponse.from(quotes.quote(bag, request.zoneId(), request.giftWrap()));
    }

    /**
     * Places the order. The browser sends a fresh Idempotency-Key when the checkout page opens; sending
     * the same key again (double click, retry after a lost answer) returns the first order instead of a new one.
     */
    @PostMapping("/api/v1/orders")
    ResponseEntity<PlacedOrderResponse> place(@CookieValue(name = Bags.COOKIE, required = false) String bagToken,
            @RequestHeader(name = IDEMPOTENCY_HEADER, required = false) String idempotencyKey,
            @Valid @RequestBody PlaceOrderRequest request, HttpServletRequest http) {
        if (idempotencyKey == null || !idempotencyKey.matches("[A-Za-z0-9-]{16,80}")) {
            throw new InvalidRequestException("Please reload the checkout page and try again.");
        }
        rateLimiter.count("place-order", http.getRemoteAddr(), ordersPerTenMinutes, Duration.ofMinutes(10));
        OrderPlacement.PlacedOrder placed;
        try {
            placed = placement.place(bagToken, request, idempotencyKey);
        } catch (DataIntegrityViolationException sameKeyAtTheSameMoment) {
            // Two identical submits raced; the other one won, so answer with its order.
            placed = placement.findPlaced(idempotencyKey).orElseThrow(() -> sameKeyAtTheSameMoment);
        }
        return ResponseEntity.status(placed.repeated() ? HttpStatus.OK : HttpStatus.CREATED)
                .body(new PlacedOrderResponse(placed.orderNumber(), placed.trackingToken()));
    }

    @GetMapping("/api/v1/orders/{orderNumber}")
    OrderViews.CustomerOrderView byLink(@PathVariable String orderNumber, @RequestParam(name = "t", required = false) String token,
            HttpServletRequest http) {
        rateLimiter.count("order-lookup", http.getRemoteAddr(), LOOKUPS_PER_MINUTE * 3, Duration.ofMinutes(1));
        return queries.byLink(orderNumber, token);
    }

    @PostMapping("/api/v1/orders/track")
    OrderViews.CustomerOrderView track(@Valid @RequestBody TrackRequest request, HttpServletRequest http) {
        rateLimiter.count("order-track", http.getRemoteAddr(), LOOKUPS_PER_MINUTE, Duration.ofMinutes(1));
        return queries.byContact(request.orderNumber(), request.contact());
    }
}
