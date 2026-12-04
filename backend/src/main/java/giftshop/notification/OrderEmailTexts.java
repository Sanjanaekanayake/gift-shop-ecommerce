package giftshop.notification;

import giftshop.orders.OrderMessages.OrderEmailDetails;
import giftshop.orders.OrderProgressed.Milestone;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** The words of the order emails. Plain text, so they read well in every mail app. */
final class OrderEmailTexts {

    record Email(String subject, String body) {
    }

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.ENGLISH);

    private OrderEmailTexts() {
    }

    static Email confirmation(OrderEmailDetails order, String orderLink) {
        StringBuilder body = new StringBuilder()
                .append("Hello ").append(order.buyerName()).append(",\n\n")
                .append("Thank you for your order! We've received it and will confirm it soon.\n\n")
                .append("Order number: ").append(order.orderNumber()).append('\n')
                .append("Delivering to: ").append(order.recipientName()).append(", ").append(order.deliveryAddress())
                .append(" (").append(order.zoneName()).append(")\n")
                .append("Delivery: ").append(deliveryTime(order)).append("\n\n");
        for (OrderEmailDetails.Item item : order.items()) {
            body.append("  ").append(item.quantity()).append(" × ").append(item.name()).append("   ")
                    .append(rupees(item.lineTotal())).append('\n');
        }
        body.append('\n').append("Subtotal: ").append(rupees(order.subtotal())).append('\n');
        if (order.giftWrapFee().signum() > 0) {
            body.append("Gift wrapping: ").append(rupees(order.giftWrapFee())).append('\n');
        }
        body.append("Delivery: ").append(order.deliveryFee().signum() == 0 ? "Free" : rupees(order.deliveryFee())).append('\n')
                .append("Total to pay in cash on delivery: ").append(rupees(order.grandTotal())).append("\n\n");
        if (order.giftMessage() != null) {
            body.append("Your gift message: \"").append(order.giftMessage()).append("\"\n\n");
        }
        body.append("See your order at any time:\n").append(orderLink).append("\n\n")
                .append("With love,\nAachi's\n");
        return new Email("Your Aachi's order " + order.orderNumber(), body.toString());
    }

    static Email progress(OrderEmailDetails order, Milestone milestone, String orderLink) {
        String news = switch (milestone) {
            case CONFIRMED -> "Good news: your order is confirmed. We'll deliver it on " + deliveryTime(order) + ".";
            case OUT_FOR_DELIVERY -> "Your gift for " + order.recipientName() + " is on its way! Please keep "
                    + rupees(order.grandTotal()) + " ready in cash.";
            case DELIVERED -> "Your gift has been delivered to " + order.recipientName() + ". Thank you for choosing Aachi's!";
            case DELIVERY_FAILED -> "We couldn't deliver your gift to " + order.recipientName()
                    + " this time. We'll call you to arrange another delivery.";
            case CANCELLED -> "Your order has been cancelled"
                    + (order.cancelReason() == null ? "." : ": " + order.cancelReason()) + "\nNo payment is due.";
        };
        String subject = switch (milestone) {
            case CONFIRMED -> "Order " + order.orderNumber() + " is confirmed";
            case OUT_FOR_DELIVERY -> "Order " + order.orderNumber() + " is out for delivery";
            case DELIVERED -> "Order " + order.orderNumber() + " was delivered";
            case DELIVERY_FAILED -> "We missed the delivery of order " + order.orderNumber();
            case CANCELLED -> "Order " + order.orderNumber() + " was cancelled";
        };
        String body = "Hello " + order.buyerName() + ",\n\n" + news + "\n\nYour order:\n" + orderLink
                + "\n\nWith love,\nAachi's\n";
        return new Email(subject, body);
    }

    static Email newOrderForShop(OrderEmailDetails order, String adminHint) {
        StringBuilder body = new StringBuilder()
                .append("New order ").append(order.orderNumber()).append(" from ").append(order.buyerName()).append('\n')
                .append("Delivery: ").append(deliveryTime(order)).append(" to ").append(order.zoneName()).append('\n')
                .append("Total: ").append(rupees(order.grandTotal())).append(" (cash on delivery)\n\n");
        for (OrderEmailDetails.Item item : order.items()) {
            body.append("  ").append(item.quantity()).append(" × ").append(item.name()).append('\n');
        }
        body.append('\n').append(adminHint).append('\n');
        return new Email("New order " + order.orderNumber(), body.toString());
    }

    private static String deliveryTime(OrderEmailDetails order) {
        String day = DAY.format(order.deliveryDate());
        return order.deliveryWindowLabel() == null ? day : day + ", " + order.deliveryWindowLabel().toLowerCase(Locale.ENGLISH);
    }

    static String rupees(BigDecimal amount) {
        DecimalFormat format = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.ENGLISH));
        return "Rs. " + format.format(amount);
    }
}
