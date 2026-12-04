package giftshop.notification;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param from      sender of customer emails, e.g. "Aachi's <orders@example.com>"
 * @param shopUrl   public address of the shop, used for links in emails (no trailing slash)
 * @param shopInbox where "new order" alerts for the shop go; empty to send none
 */
@ConfigurationProperties("giftshop.notifications")
record NotificationProperties(String from, String shopUrl, String shopInbox) {

    String link(String path) {
        String base = shopUrl.endsWith("/") ? shopUrl.substring(0, shopUrl.length() - 1) : shopUrl;
        return base + path;
    }
}
