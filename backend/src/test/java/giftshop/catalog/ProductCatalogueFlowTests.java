package giftshop.catalog;

import giftshop.TestBrowser;
import giftshop.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.http.HttpResponse;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Stage 3 acceptance over real HTTP: an admin publishes a product and it appears on its category and
 * occasion pages and its own page, without any code change. Also covers prices, pictures, the stock
 * ledger and deletion. Needs Docker (Testcontainers), so it runs in CI and Codespaces.
 */
@Testcontainers(disabledWithoutDocker = true)
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "giftshop.initial-admin.email=product.admin@example.com",
        "giftshop.initial-admin.password=" + ProductCatalogueFlowTests.ADMIN_PASSWORD,
        "giftshop.initial-admin.first-name=Nila",
        "giftshop.media.local-folder=target/test-uploads"})
class ProductCatalogueFlowTests {

    static final String ADMIN_PASSWORD = "product-admin-password";

    @LocalServerPort
    int port;

    private TestBrowser admin;
    private TestBrowser shopper;

    @BeforeEach
    void signIn() throws Exception {
        admin = new TestBrowser(port).signIn("product.admin@example.com", ADMIN_PASSWORD);
        shopper = new TestBrowser(port);
    }

    @Test
    void publishedProductAppearsInTheShop() throws Exception {
        String chocolates = idOfSlug(admin.get("/api/v1/admin/categories").body(), "chocolates");
        String birthday = idOfSlug(admin.get("/api/v1/admin/occasions").body(), "birthday");

        HttpResponse<String> created = admin.post("/api/v1/admin/products",
                product("Caramel Truffle Tin", "DRAFT", "1850.00", "null", 12, chocolates, birthday));
        assertThat(created.statusCode()).isEqualTo(201);
        assertThat(created.body()).contains("\"slug\":\"caramel-truffle-tin\"", "\"sku\":\"CARAMEL-TRUFFLE-TIN\"",
                "\"stockOnHand\":12", "\"price\":1850.00");
        String id = textValue(created.body(), "id");

        assertThat(shopper.get("/api/v1/products?category=chocolates").body()).doesNotContain("caramel-truffle-tin");
        assertThat(shopper.get("/api/v1/products/caramel-truffle-tin").statusCode()).isEqualTo(404);

        assertThat(admin.put("/api/v1/admin/products/" + id,
                product("Caramel Truffle Tin", "ACTIVE", "1850.00", "2200.00", null, chocolates, birthday)).statusCode())
                .isEqualTo(200);

        String imageUrl = textValue(admin.upload("/api/v1/admin/products/" + id + "/images", "image",
                "tin.png", "image/png", png(800, 800)).body(), "url");
        assertThat(imageUrl).matches("/api/v1/media/products/[0-9a-f]{32}\\.png");

        String categoryPage = shopper.get("/api/v1/products?category=chocolates").body();
        assertThat(categoryPage).contains("\"slug\":\"caramel-truffle-tin\"", "\"compareAtPrice\":2200.00",
                "\"categoryName\":\"Chocolates\"", "\"imageUrl\":\"" + imageUrl + "\"", "\"inStock\":true");
        assertThat(shopper.get("/api/v1/products?occasion=birthday").body()).contains("caramel-truffle-tin");
        assertThat(shopper.get("/api/v1/products?occasion=anniversary").body()).doesNotContain("caramel-truffle-tin");

        HttpResponse<String> productPage = shopper.get("/api/v1/products/caramel-truffle-tin");
        assertThat(productPage.statusCode()).isEqualTo(200);
        assertThat(productPage.body()).contains("\"name\":\"Caramel Truffle Tin\"", "{\"slug\":\"birthday\",\"name\":\"Birthday\"}")
                .doesNotContain("stockOnHand", "\"id\"");
    }

    @Test
    void stockChangesAreLockedAndRecorded() throws Exception {
        String id = textValue(admin.post("/api/v1/admin/products",
                product("Stock Check Box", "ACTIVE", "990.00", "null", 5, null, null)).body(), "id");

        HttpResponse<String> damaged = admin.post("/api/v1/admin/products/" + id + "/stock-movements",
                "{\"type\":\"DAMAGED\",\"quantity\":2,\"reason\":\"Crushed\"}");
        assertThat(damaged.statusCode()).isEqualTo(201);
        assertThat(damaged.body()).contains("\"quantity\":-2", "\"stockAfter\":3", "\"recordedBy\":\"Nila\"");

        HttpResponse<String> tooMany = admin.post("/api/v1/admin/products/" + id + "/stock-movements",
                "{\"type\":\"EXPIRED\",\"quantity\":4,\"reason\":\"\"}");
        assertThat(tooMany.statusCode()).isEqualTo(409);
        assertThat(tooMany.body()).contains("Only 3 in stock");

        assertThat(admin.post("/api/v1/admin/products/" + id + "/stock-movements",
                "{\"type\":\"ADJUSTMENT\",\"quantity\":0,\"reason\":\"Counted\"}").body()).contains("\"stockAfter\":0");
        assertThat(admin.post("/api/v1/admin/products/" + id + "/stock-movements",
                "{\"type\":\"SALE\",\"quantity\":1,\"reason\":\"\"}").statusCode()).isEqualTo(400);

        assertThat(admin.get("/api/v1/admin/products/" + id + "/stock-movements").body())
                .contains("\"type\":\"ADJUSTMENT\"", "\"type\":\"DAMAGED\"", "\"reason\":\"Opening stock\"");
        assertThat(shopper.get("/api/v1/products/stock-check-box").body()).contains("\"inStock\":false");

        // Saving the form never overwrites the stock count.
        admin.put("/api/v1/admin/products/" + id, product("Stock Check Box", "ACTIVE", "990.00", "null", 50, null, null));
        assertThat(admin.get("/api/v1/admin/products/" + id).body()).contains("\"stockOnHand\":0");
    }

    @Test
    void pricesAndCodesAreChecked() throws Exception {
        HttpResponse<String> wasPriceTooLow = admin.post("/api/v1/admin/products",
                product("Offer Check", "DRAFT", "1000.00", "900.00", 0, null, null));
        assertThat(wasPriceTooLow.statusCode()).isEqualTo(400);
        assertThat(wasPriceTooLow.body()).contains("\"compareAtPrice\":");

        HttpResponse<String> negative = admin.post("/api/v1/admin/products",
                product("Negative Check", "DRAFT", "-1", "null", 0, null, null));
        assertThat(negative.body()).contains("\"price\":\"The price cannot be negative.\"");

        assertThat(admin.post("/api/v1/admin/products", product("Twin Box", "DRAFT", "500.00", "null", 0, null, null)).body())
                .contains("\"sku\":\"TWIN-BOX\"");
        HttpResponse<String> sameSku = admin.post("/api/v1/admin/products",
                product("Twin Box Large", "DRAFT", "800.00", "null", 0, null, null).replace("\"sku\":\"\"", "\"sku\":\"twin-box\""));
        assertThat(sameSku.statusCode()).isEqualTo(400);
        assertThat(sameSku.body()).contains("\"sku\":\"Another product already uses this SKU.\"");

        HttpResponse<String> sameName = admin.post("/api/v1/admin/products",
                product("Twin Box", "DRAFT", "500.00", "null", 0, null, null));
        assertThat(sameName.statusCode()).isEqualTo(409);
        assertThat(sameName.body()).contains("web address");
    }

    @Test
    void neverOrderedProductsCanBeDeletedWithTheirPictures() throws Exception {
        String id = textValue(admin.post("/api/v1/admin/products",
                product("Short Lived Box", "ACTIVE", "700.00", "null", 3, null, null)).body(), "id");
        String imageUrl = textValue(admin.upload("/api/v1/admin/products/" + id + "/images", "image",
                "box.png", "image/png", png(40, 40)).body(), "url");

        assertThat(admin.delete("/api/v1/admin/products/" + id).statusCode()).isEqualTo(204);

        assertThat(admin.get("/api/v1/admin/products/" + id).statusCode()).isEqualTo(404);
        assertThat(shopper.getBytes(imageUrl).statusCode()).isEqualTo(404);
    }

    @Test
    void shoppersCannotManageProducts() throws Exception {
        assertThat(shopper.get("/api/v1/auth/csrf").statusCode()).isEqualTo(204);

        assertThat(shopper.get("/api/v1/admin/products").statusCode()).isEqualTo(401);
        assertThat(shopper.post("/api/v1/admin/products", product("Sneaky", "ACTIVE", "1.00", "null", 0, null, null))
                .statusCode()).isEqualTo(401);
    }

    /** A product request; categoryId / occasionId may be null, compareAtPrice is JSON (a number or null). */
    private static String product(String name, String status, String price, String compareAtPrice, Integer openingStock,
            String categoryId, String occasionId) {
        return """
                {"name":"%s","slug":"","shortDescription":"Made for testing","description":"","brand":"","tagLabel":"",
                 "status":"%s","featured":false,"giftWrappable":true,"perishable":false,
                 "price":%s,"compareAtPrice":%s,"sku":"","weightGrams":null,"lowStockAlert":3,"openingStock":%s,
                 "categoryIds":[%s],"occasionIds":[%s]}
                """.formatted(name, status, price, compareAtPrice, openingStock,
                categoryId == null ? "" : "\"" + categoryId + "\"", occasionId == null ? "" : "\"" + occasionId + "\"");
    }

    private static String idOfSlug(String json, String slug) {
        Matcher matcher = Pattern.compile("\"id\":\"([0-9a-f-]{36})\",\"name\":\"[^\"]*\",\"slug\":\"" + slug + "\"").matcher(json);
        assertThat(matcher.find()).as("%s in %s", slug, json).isTrue();
        return matcher.group(1);
    }

    private static String textValue(String json, String field) {
        Matcher matcher = Pattern.compile("\"" + field + "\":\"([^\"]*)\"").matcher(json);
        assertThat(matcher.find()).as("%s in %s", field, json).isTrue();
        return matcher.group(1);
    }

    private static byte[] png(int width, int height) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "png", bytes);
        return bytes.toByteArray();
    }
}
