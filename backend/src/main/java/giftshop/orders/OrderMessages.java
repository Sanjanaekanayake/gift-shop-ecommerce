package giftshop.orders;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** The orders module's entry point for notifications: what an email about an order needs to say. */
@Service
@Transactional(readOnly = true)
public class OrderMessages {

    /**
     * @param trackingPath the customer's private order link, relative to the shop (e.g. /order/AC-10001?t=...)
     */
    public record OrderEmailDetails(String orderNumber, String buyerName, String buyerEmail, String recipientName,
            String deliveryAddress, String zoneName, LocalDate deliveryDate, String deliveryWindowLabel,
            boolean giftWrap, String giftMessage, List<Item> items, BigDecimal subtotal, BigDecimal giftWrapFee,
            BigDecimal deliveryFee, BigDecimal grandTotal, String trackingPath, String cancelReason) {

        public record Item(String name, int quantity, BigDecimal lineTotal) {
        }
    }

    private final CustomerOrderRepository orders;
    private final TrackingTokens trackingTokens;

    OrderMessages(CustomerOrderRepository orders, TrackingTokens trackingTokens) {
        this.orders = orders;
        this.trackingTokens = trackingTokens;
    }

    public Optional<OrderEmailDetails> forEmail(UUID orderId) {
        return orders.findById(orderId).map(order -> new OrderEmailDetails(order.getOrderNumber(), order.getBuyerName(),
                order.getBuyerEmail(), order.getRecipientName(),
                Stream.of(order.getAddressLine1(), order.getAddressLine2(), order.getCity())
                        .filter(part -> part != null && !part.isBlank()).collect(Collectors.joining(", ")),
                order.getZoneName(), order.getDeliveryDate(),
                order.getDeliveryWindow() == null ? null : order.getDeliveryWindow().label(),
                order.isGiftWrap(), order.getGiftMessage(),
                order.getLines().stream().map(line -> new OrderEmailDetails.Item(line.getProductName(), line.getQuantity(),
                        line.getLineTotal())).toList(),
                order.getSubtotal(), order.getGiftWrapFee(), order.getDeliveryFee(), order.getGrandTotal(),
                "/order/" + order.getOrderNumber() + "?t=" + trackingTokens.tokenFor(order.getId()),
                order.getCancelReason()));
    }
}
