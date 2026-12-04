package giftshop.orders;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Orders for the admin app. Every action answers with the whole order, including which actions are
 * possible next, so the page can simply redraw.
 */
@RestController
@RequestMapping("/api/v1/admin/orders")
class OrderAdminController {

    record CourierRequest(
            @Size(max = 80, message = "Use at most 80 characters.") String courierName,
            @Size(max = 80, message = "Use at most 80 characters.") String trackingReference,
            @Size(max = 20, message = "Use at most 20 characters.") String riderPhone,
            @DecimalMin(value = "0", message = "Cannot be negative.") @Digits(integer = 8, fraction = 2, message = "Use at most 2 decimals.")
            BigDecimal costToStore,
            @Size(max = 255, message = "Use at most 255 characters.") String notes) {
    }

    record DeliveredRequest(
            boolean cashCollected,
            @Digits(integer = 8, fraction = 2, message = "Use at most 2 decimals.") BigDecimal amountCollected,
            @Size(max = 120, message = "Use at most 120 characters.") String collectedBy,
            @Size(max = 255, message = "Use at most 255 characters.") String note) {
    }

    record NoteRequest(@Size(max = 255, message = "Use at most 255 characters.") String note) {
    }

    record CancelRequest(@Size(max = 255, message = "Use at most 255 characters.") String reason) {
    }

    record PaymentRequest(
            @NotNull(message = "Choose what happened.") PaymentStatus status,
            @Digits(integer = 8, fraction = 2, message = "Use at most 2 decimals.") BigDecimal amountCollected,
            @Size(max = 120, message = "Use at most 120 characters.") String collectedBy,
            @Size(max = 255, message = "Use at most 255 characters.") String note) {
    }

    private final OrderQueries queries;
    private final OrderFulfilment fulfilment;

    OrderAdminController(OrderQueries queries, OrderFulfilment fulfilment) {
        this.queries = queries;
        this.fulfilment = fulfilment;
    }

    @GetMapping
    OrderQueries.OrderPage list(@RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate deliveryDate,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page) {
        return queries.list(status, deliveryDate, q, page);
    }

    @GetMapping("/overview")
    OrderQueries.Overview overview() {
        return queries.overview();
    }

    @GetMapping("/{id}")
    OrderViews.AdminOrderDetail get(@PathVariable UUID id) {
        return queries.detail(id);
    }

    @PostMapping("/{id}/confirm")
    OrderViews.AdminOrderDetail confirm(@PathVariable UUID id) {
        fulfilment.confirm(id);
        return queries.detail(id);
    }

    @PostMapping("/{id}/pack")
    OrderViews.AdminOrderDetail pack(@PathVariable UUID id) {
        fulfilment.pack(id);
        return queries.detail(id);
    }

    @PutMapping("/{id}/courier")
    OrderViews.AdminOrderDetail courier(@PathVariable UUID id, @Valid @RequestBody CourierRequest request) {
        fulfilment.arrangeCourier(id, new OrderFulfilment.CourierDetails(request.courierName(),
                request.trackingReference(), request.riderPhone(), request.costToStore(), request.notes()));
        return queries.detail(id);
    }

    @PostMapping("/{id}/dispatch")
    OrderViews.AdminOrderDetail dispatch(@PathVariable UUID id) {
        fulfilment.dispatch(id);
        return queries.detail(id);
    }

    @PostMapping("/{id}/delivered")
    OrderViews.AdminOrderDetail delivered(@PathVariable UUID id, @Valid @RequestBody DeliveredRequest request) {
        fulfilment.markDelivered(id, request.cashCollected(), request.amountCollected(),
                request.collectedBy(), request.note());
        return queries.detail(id);
    }

    @PostMapping("/{id}/delivery-failed")
    OrderViews.AdminOrderDetail deliveryFailed(@PathVariable UUID id, @Valid @RequestBody NoteRequest request) {
        fulfilment.markDeliveryFailed(id, request.note());
        return queries.detail(id);
    }

    @PostMapping("/{id}/returned")
    OrderViews.AdminOrderDetail returned(@PathVariable UUID id, @Valid @RequestBody NoteRequest request) {
        fulfilment.markReturned(id, request.note());
        return queries.detail(id);
    }

    @PostMapping("/{id}/payment")
    OrderViews.AdminOrderDetail payment(@PathVariable UUID id, @Valid @RequestBody PaymentRequest request) {
        fulfilment.changePayment(id, request.status(), request.amountCollected(),
                request.collectedBy(), request.note());
        return queries.detail(id);
    }

    @PostMapping("/{id}/cancel")
    OrderViews.AdminOrderDetail cancel(@PathVariable UUID id, @Valid @RequestBody CancelRequest request) {
        fulfilment.cancel(id, request.reason());
        return queries.detail(id);
    }
}
