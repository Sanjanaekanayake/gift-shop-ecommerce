package giftshop.notification;

import giftshop.orders.OrderMessages;
import giftshop.orders.OrderMessages.OrderEmailDetails;
import giftshop.orders.OrderPlaced;
import giftshop.orders.OrderProgressed;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Sends the order emails. The listeners run after the order's transaction commits, in the background.
 * Spring Modulith keeps each event until its email is sent (the event_publication table), so an email
 * that fails (mail server down, restart) is sent again later by {@link UnsentEmailRetry}.
 */
@Component
@EnableConfigurationProperties(NotificationProperties.class)
class OrderEmails {

    private static final Logger log = LoggerFactory.getLogger(OrderEmails.class);

    private final OrderMessages orders;
    private final JavaMailSender mail;
    private final NotificationProperties properties;

    OrderEmails(OrderMessages orders, JavaMailSender mail, NotificationProperties properties) {
        this.orders = orders;
        this.mail = mail;
        this.properties = properties;
    }

    @ApplicationModuleListener
    void onOrderPlaced(OrderPlaced event) {
        OrderEmailDetails order = orders.forEmail(event.orderId()).orElse(null);
        if (order == null) {
            return;
        }
        send(order.buyerEmail(), OrderEmailTexts.confirmation(order, properties.link(order.trackingPath())));
        if (properties.shopInbox() != null && !properties.shopInbox().isBlank()) {
            send(properties.shopInbox(), OrderEmailTexts.newOrderForShop(order, "Open the admin app to confirm it."));
        }
        log.info("Sent confirmation email for order {}", order.orderNumber());
    }

    @ApplicationModuleListener
    void onOrderProgressed(OrderProgressed event) {
        OrderEmailDetails order = orders.forEmail(event.orderId()).orElse(null);
        if (order == null) {
            return;
        }
        send(order.buyerEmail(), OrderEmailTexts.progress(order, event.milestone(), properties.link(order.trackingPath())));
        log.info("Sent {} email for order {}", event.milestone(), order.orderNumber());
    }

    private void send(String to, OrderEmailTexts.Email email) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.from());
        message.setTo(to);
        message.setSubject(email.subject());
        message.setText(email.body());
        mail.send(message);
    }
}
