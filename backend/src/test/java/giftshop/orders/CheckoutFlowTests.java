package giftshop.orders;

import giftshop.TestBrowser;
import giftshop.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Stages 4–7 and 9 over real HTTP: a guest fills a bag, gets a server-worked-out total, places a cash-on-
 * delivery order (once, even when the submit is repeated), the shop fulfils it and records the cash, and the
 * customer follows it. Also: no overselling under concurrent checkouts, cancelling returns stock once, and a
 * full delivery window is refused. Needs Docker (Testcontainers), so it runs in CI and Codespaces.
 */
@Testcontainers(disabledWithoutDocker = true)
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "giftshop.initial-admin.email=orders.admin@example.com",
        "giftshop.initial-admin.password=" + CheckoutFlowTests.ADMIN_PASSWORD,
        "giftshop.initial-admin.first-name=Ravi",
        "giftshop.orders.max-orders-per-client=1000",   // every test shopper comes from 127.0.0.1
        "giftshop.media.local-folder=target/test-uploads"})
class CheckoutFlowTests {

    static final String ADMIN_PASSWORD = "orders-admin-password";

    @LocalServerPort
    int port;

    private TestBrowser admin;

    @BeforeEach
    void signIn() throws Exception {
        admin = new TestBrowser(port).signIn("orders.admin@example.com", ADMIN_PASSWORD);
    }

    @Test
    void guestOrdersAGiftAndTheShopDeliversIt() throws Exception {
        String productId = activeProduct("Rose Truffles", "1500.00", 5);
        TestBrowser shopper = new TestBrowser(port);
        addToBag(shopper, "rose-truffles", 2);

        Slot slot = firstSlot(shopper, "ANYTIME");
        String quote = shopper.post("/api/v1/checkout/quote", "{\"zoneId\":\"" + slot.zoneId() + "\",\"giftWrap\":true}").body();
        assertThat(quote).contains("\"subtotal\":3000.00", "\"giftWrapFee\":350.00", "\"readyToOrder\":true");
        String total = number(quote, "grandTotal");

        String key = UUID.randomUUID().toString();
        HttpResponse<String> placed = placeOrder(shopper, slot, total, key);
        assertThat(placed.statusCode()).as(placed.body()).isEqualTo(201);
        String orderNumber = text(placed.body(), "orderNumber");
        String token = text(placed.body(), "trackingToken");
        assertThat(orderNumber).matches("AC-\\d{5,}");

        HttpResponse<String> repeated = placeOrder(shopper, slot, total, key);
        assertThat(repeated.statusCode()).isEqualTo(200);
        assertThat(text(repeated.body(), "orderNumber")).isEqualTo(orderNumber);
        assertThat(shopper.get("/api/v1/bag").body()).contains("\"itemCount\":0");
        assertThat(admin.get("/api/v1/admin/products/" + productId).body()).contains("\"stockOnHand\":3");

        assertThat(shopper.get("/api/v1/orders/" + orderNumber + "?t=" + token).body())
                .contains("\"statusLabel\":\"Placed. We'll confirm it soon.\"", "\"giftMessage\":\"Happy birthday!\"");
        assertThat(shopper.get("/api/v1/orders/" + orderNumber + "?t=wrong").statusCode()).isEqualTo(404);
        assertThat(shopper.post("/api/v1/orders/track", "{\"orderNumber\":\"" + orderNumber + "\",\"contact\":\"+94 77 123 4567\"}")
                .statusCode()).isEqualTo(200);
        assertThat(shopper.post("/api/v1/orders/track", "{\"orderNumber\":\"" + orderNumber + "\",\"contact\":\"0770000000\"}")
                .statusCode()).isEqualTo(404);

        String orderId = orderIdOf(orderNumber);
        assertThat(admin.post("/api/v1/admin/orders/" + orderId + "/dispatch", "{}").statusCode()).isEqualTo(409);
        assertThat(admin.post("/api/v1/admin/orders/" + orderId + "/confirm", "{}").body()).contains("\"status\":\"CONFIRMED\"");
        assertThat(admin.post("/api/v1/admin/orders/" + orderId + "/confirm", "{}").statusCode()).isEqualTo(200);
        admin.post("/api/v1/admin/orders/" + orderId + "/pack", "{}");
        admin.put("/api/v1/admin/orders/" + orderId + "/courier", "{\"courierName\":\"Own rider\",\"riderPhone\":\"071 555 1234\"}");
        assertThat(admin.post("/api/v1/admin/orders/" + orderId + "/dispatch", "{}").body()).contains("\"status\":\"OUT_FOR_DELIVERY\"");
        assertThat(admin.post("/api/v1/admin/orders/" + orderId + "/cancel", "{\"reason\":\"Too late\"}").statusCode()).isEqualTo(409);

        String delivered = admin.post("/api/v1/admin/orders/" + orderId + "/delivered",
                "{\"cashCollected\":true,\"amountCollected\":" + total + ",\"collectedBy\":\"Kamal\"}").body();
        assertThat(delivered).contains("\"status\":\"COMPLETED\"", "\"status\":\"COLLECTED\"", "\"status\":\"DELIVERED\"",
                "\"changedBy\":\"Ravi\"");
        assertThat(admin.post("/api/v1/admin/orders/" + orderId + "/payment", "{\"status\":\"SETTLED\"}").body())
                .contains("\"status\":\"SETTLED\"");
        assertThat(shopper.get("/api/v1/orders/" + orderNumber + "?t=" + token).body())
                .contains("\"statusLabel\":\"Delivered\"", "\"paid\":true", "Out for delivery");
    }

    @Test
    void concurrentCheckoutsCannotSellTheLastGiftTwice() throws Exception {
        String productId = activeProduct("Last Hamper", "4000.00", 1);
        List<TestBrowser> shoppers = new ArrayList<>();
        for (int count = 0; count < 5; count++) {
            TestBrowser shopper = new TestBrowser(port);
            addToBag(shopper, "last-hamper", 1);
            shoppers.add(shopper);
        }
        Slot slot = firstSlot(shoppers.getFirst(), "ANYTIME");
        String total = number(shoppers.getFirst().post("/api/v1/checkout/quote",
                "{\"zoneId\":\"" + slot.zoneId() + "\",\"giftWrap\":true}").body(), "grandTotal");

        List<Callable<Integer>> checkouts = shoppers.stream()
                .map(shopper -> (Callable<Integer>) () -> placeOrder(shopper, slot, total, UUID.randomUUID().toString()).statusCode())
                .toList();
        List<Integer> statuses = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(shoppers.size())) {
            for (Future<Integer> result : pool.invokeAll(checkouts)) {
                statuses.add(result.get());
            }
        }

        assertThat(statuses).containsOnlyOnce(201);
        assertThat(statuses).filteredOn(status -> status != 201).containsOnly(409);
        assertThat(admin.get("/api/v1/admin/products/" + productId).body()).contains("\"stockOnHand\":0");
        assertThat(admin.get("/api/v1/admin/products/" + productId + "/stock-movements").body().split("\"type\":\"SALE\"", -1))
                .hasSize(2);
    }

    @Test
    void cancellingAnOrderReturnsItsStockOnce() throws Exception {
        String productId = activeProduct("Cancel Box", "900.00", 4);
        TestBrowser shopper = new TestBrowser(port);
        addToBag(shopper, "cancel-box", 3);
        Slot slot = firstSlot(shopper, "ANYTIME");
        String total = number(shopper.post("/api/v1/checkout/quote", "{\"zoneId\":\"" + slot.zoneId() + "\",\"giftWrap\":true}").body(),
                "grandTotal");
        String orderNumber = text(placeOrder(shopper, slot, total, UUID.randomUUID().toString()).body(), "orderNumber");
        String orderId = orderIdOf(orderNumber);
        assertThat(admin.get("/api/v1/admin/products/" + productId).body()).contains("\"stockOnHand\":1");

        assertThat(admin.post("/api/v1/admin/orders/" + orderId + "/cancel", "{\"reason\":\"\"}").statusCode()).isEqualTo(400);
        assertThat(admin.post("/api/v1/admin/orders/" + orderId + "/cancel", "{\"reason\":\"Customer asked\"}").body())
                .contains("\"status\":\"CANCELLED\"", "\"cancelReason\":\"Customer asked\"");
        assertThat(admin.post("/api/v1/admin/orders/" + orderId + "/cancel", "{\"reason\":\"Again\"}").statusCode()).isEqualTo(200);

        assertThat(admin.get("/api/v1/admin/products/" + productId).body()).contains("\"stockOnHand\":4");
        assertThat(admin.get("/api/v1/admin/products/" + productId + "/stock-movements").body()
                .split("\"type\":\"CANCEL_RETURN\"", -1)).hasSize(2);
    }

    @Test
    void aFullDeliveryWindowIsRefusedAndPriceChangesAreCaught() throws Exception {
        activeProduct("Window Box", "700.00", 10);
        TestBrowser first = new TestBrowser(port);
        TestBrowser second = new TestBrowser(port);
        addToBag(first, "window-box", 1);
        addToBag(second, "window-box", 1);
        Slot slot = firstSlot(first, "EVENING");
        String total = number(first.post("/api/v1/checkout/quote", "{\"zoneId\":\"" + slot.zoneId() + "\",\"giftWrap\":true}").body(),
                "grandTotal");

        HttpResponse<String> changedPrice = placeOrder(second, slot, "1.00", UUID.randomUUID().toString());
        assertThat(changedPrice.statusCode()).isEqualTo(409);
        assertThat(changedPrice.body()).contains("changed");

        String booked = admin.get("/api/v1/admin/delivery/bookings").body();
        int alreadyBooked = bookedCount(booked, slot.date(), "EVENING");
        setOrdersPerWindow(alreadyBooked + 1);
        try {
            assertThat(placeOrder(first, slot, total, UUID.randomUUID().toString()).statusCode()).isEqualTo(201);
            HttpResponse<String> full = placeOrder(second, slot, total, UUID.randomUUID().toString());
            assertThat(full.statusCode()).isEqualTo(409);
            assertThat(full.body()).contains("fully booked");
            // The checkout page now offers the window as full.
            Matcher day = Pattern.compile("\\{\"date\":\"" + slot.date() + "\",\"windows\":\\[(.*?)\\]\\}")
                    .matcher(second.get("/api/v1/delivery/dates?zoneId=" + slot.zoneId()).body());
            assertThat(day.find()).isTrue();
            assertThat(day.group(1)).containsPattern("\"window\":\"EVENING\",\"label\":\"[^\"]*\",\"available\":false");
        } finally {
            setOrdersPerWindow(0);
        }
    }

    @Test
    void shoppersCannotSeeOrManageOrders() throws Exception {
        TestBrowser shopper = new TestBrowser(port);
        shopper.get("/api/v1/auth/csrf");
        assertThat(shopper.get("/api/v1/admin/orders").statusCode()).isEqualTo(401);
        assertThat(shopper.get("/api/v1/admin/settings").statusCode()).isEqualTo(401);
        assertThat(shopper.post("/api/v1/orders", "{}", "Idempotency-Key", UUID.randomUUID().toString()).statusCode()).isEqualTo(400);
    }

    private record Slot(String zoneId, String date, String window) {
    }

    private String activeProduct(String name, String price, int stock) throws Exception {
        HttpResponse<String> created = admin.post("/api/v1/admin/products", """
                {"name":"%s","slug":"","shortDescription":"For checkout tests","description":"","brand":"","tagLabel":"",
                 "status":"ACTIVE","featured":false,"giftWrappable":true,"perishable":false,
                 "price":%s,"compareAtPrice":null,"sku":"","weightGrams":null,"lowStockAlert":1,"openingStock":%d,
                 "categoryIds":[],"occasionIds":[]}
                """.formatted(name, price, stock));
        assertThat(created.statusCode()).as(created.body()).isEqualTo(201);
        return text(created.body(), "id");
    }

    private static void addToBag(TestBrowser shopper, String slug, int quantity) throws Exception {
        shopper.get("/api/v1/auth/csrf");
        HttpResponse<String> added = shopper.post("/api/v1/bag/items", "{\"productSlug\":\"" + slug + "\",\"quantity\":" + quantity + "}");
        assertThat(added.statusCode()).as(added.body()).isEqualTo(200);
    }

    /** The first zone and the first date offering the window. */
    private static Slot firstSlot(TestBrowser shopper, String window) throws Exception {
        String zoneId = text(shopper.get("/api/v1/delivery/zones").body(), "id");
        String days = shopper.get("/api/v1/delivery/dates?zoneId=" + zoneId).body();
        Matcher day = Pattern.compile("\\{\"date\":\"([0-9-]{10})\",\"windows\":\\[(.*?)\\]\\}").matcher(days);
        while (day.find()) {
            if (day.group(2).contains("\"window\":\"" + window + "\",\"label\":\"" + labelStart(window))
                    && day.group(2).matches(".*\"window\":\"" + window + "\",\"label\":\"[^\"]*\",\"available\":true.*")) {
                return new Slot(zoneId, day.group(1), window);
            }
        }
        throw new AssertionError("No date offers " + window + ": " + days);
    }

    private static String labelStart(String window) {
        return switch (window) {
            case "MORNING" -> "Morning";
            case "AFTERNOON" -> "Afternoon";
            case "EVENING" -> "Evening";
            default -> "Any time";
        };
    }

    private static HttpResponse<String> placeOrder(TestBrowser shopper, Slot slot, String expectedTotal, String key)
            throws Exception {
        return shopper.post("/api/v1/orders", """
                {"buyerName":"Amara Perera","buyerEmail":"amara@example.com","buyerPhone":"077 123 4567",
                 "recipientName":"Nila","recipientPhone":"071 234 5678","addressLine1":"12 Flower Road","addressLine2":"",
                 "city":"Colombo","landmark":"","zoneId":"%s","deliveryDate":"%s","deliveryWindow":"%s","deliveryNotes":"",
                 "giftWrap":true,"giftMessage":"Happy birthday!","hidePrices":true,"expectedTotal":%s}
                """.formatted(slot.zoneId(), slot.date(), slot.window(), expectedTotal), "Idempotency-Key", key);
    }

    private String orderIdOf(String orderNumber) throws Exception {
        String list = admin.get("/api/v1/admin/orders?status=ALL&q=" + orderNumber).body();
        return text(list, "id");
    }

    private void setOrdersPerWindow(int limit) throws Exception {
        HttpResponse<String> saved = admin.put("/api/v1/admin/settings", """
                {"giftWrapFee":350,"freeDeliveryThreshold":7500,"orderCutoffHour":14,"ordersPerDeliveryWindow":%d,
                 "cashOnDeliveryEnabled":true}
                """.formatted(limit));
        assertThat(saved.statusCode()).as(saved.body()).isEqualTo(200);
    }

    private static int bookedCount(String bookings, String date, String window) {
        Matcher day = Pattern.compile("\"date\":\"" + date + "\",\"booked\":\\{([^}]*)\\}").matcher(bookings);
        if (!day.find()) {
            return 0;
        }
        Matcher count = Pattern.compile("\"" + window + "\":(\\d+)").matcher(day.group(1));
        return count.find() ? Integer.parseInt(count.group(1)) : 0;
    }

    private static String text(String json, String field) {
        Matcher matcher = Pattern.compile("\"" + field + "\":\"([^\"]*)\"").matcher(json);
        assertThat(matcher.find()).as("%s in %s", field, json).isTrue();
        return matcher.group(1);
    }

    private static String number(String json, String field) {
        Matcher matcher = Pattern.compile("\"" + field + "\":([0-9.]+)").matcher(json);
        assertThat(matcher.find()).as("%s in %s", field, json).isTrue();
        return matcher.group(1);
    }
}
