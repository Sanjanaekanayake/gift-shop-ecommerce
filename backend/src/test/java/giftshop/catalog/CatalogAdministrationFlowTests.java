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
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Stage 2 acceptance over real HTTP: an admin creates a category, gives it an image, and the shop API
 * shows it without any code change. Also covers occasions, ordering, validation and deletion.
 * Needs Docker (Testcontainers), so it runs in CI and Codespaces and is skipped locally without Docker.
 */
@Testcontainers(disabledWithoutDocker = true)
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "giftshop.initial-admin.email=catalogue.admin@example.com",
        "giftshop.initial-admin.password=" + CatalogAdministrationFlowTests.ADMIN_PASSWORD,
        "giftshop.media.local-folder=target/test-uploads"})
class CatalogAdministrationFlowTests {

    static final String ADMIN_PASSWORD = "catalogue-admin-password";
    private static final Pattern ID = Pattern.compile("\"id\":\"([0-9a-f-]{36})\"");

    @LocalServerPort
    int port;

    private TestBrowser admin;
    private TestBrowser shopper;

    @BeforeEach
    void signIn() throws Exception {
        admin = new TestBrowser(port).signIn("catalogue.admin@example.com", ADMIN_PASSWORD);
        shopper = new TestBrowser(port);
    }

    @Test
    void seededCategoriesAndOccasionsAreShownWithTheirIcons() throws Exception {
        assertThat(shopper.get("/api/v1/categories").body())
                .contains("\"slug\":\"chocolates\"", "\"icon\":\"CHOCOLATE\"", "\"slug\":\"sweet-treats\"", "\"icon\":\"SWEETS\"");
        assertThat(shopper.get("/api/v1/occasions").body()).contains("\"slug\":\"birthday\"", "\"icon\":\"CAKE\"");
    }

    @Test
    void newCategoryWithImageAppearsInTheShop() throws Exception {
        HttpResponse<String> created = admin.post("/api/v1/admin/categories", category("Party favours", "", true));
        assertThat(created.statusCode()).isEqualTo(201);
        assertThat(created.headers().firstValue("Location")).hasValueSatisfying(url -> assertThat(url).contains("/api/v1/admin/categories/"));
        assertThat(created.body()).contains("\"slug\":\"party-favours\"", "\"icon\":\"RIBBON\"", "\"imageUrl\":null");
        String id = idOf(created.body());

        HttpResponse<String> withImage = admin.upload("/api/v1/admin/categories/" + id + "/image", "image",
                "boxes.png", "image/png", png(900, 600));
        assertThat(withImage.statusCode()).isEqualTo(200);
        String imageUrl = textValue(withImage.body(), "imageUrl");
        assertThat(imageUrl).matches("/api/v1/media/categories/[0-9a-f]{32}\\.png");

        HttpResponse<byte[]> image = shopper.getBytes(imageUrl);
        assertThat(image.statusCode()).isEqualTo(200);
        assertThat(image.headers().firstValue("Content-Type")).hasValue("image/png");
        assertThat(image.headers().firstValue("Cache-Control")).hasValueSatisfying(value -> assertThat(value).contains("immutable"));
        assertThat(ImageIO.read(new ByteArrayInputStream(image.body())).getWidth()).isEqualTo(900);

        HttpResponse<String> shopList = shopper.get("/api/v1/categories");
        assertThat(shopList.statusCode()).isEqualTo(200);
        assertThat(shopList.body()).contains("\"slug\":\"party-favours\"", imageUrl).doesNotContain("\"id\"");
        assertThat(shopper.get("/api/v1/categories/party-favours").body()).contains("\"name\":\"Party favours\"");
    }

    @Test
    void hiddenCategoriesStayOutOfTheShop() throws Exception {
        assertThat(admin.post("/api/v1/admin/categories", category("Seasonal specials", "", false)).statusCode()).isEqualTo(201);

        assertThat(shopper.get("/api/v1/categories").body()).doesNotContain("seasonal-specials");
        assertThat(shopper.get("/api/v1/categories/seasonal-specials").statusCode()).isEqualTo(404);
        assertThat(admin.get("/api/v1/admin/categories").body()).contains("seasonal-specials");
    }

    @Test
    void webAddressesMustBeUnique() throws Exception {
        assertThat(admin.post("/api/v1/admin/categories", category("Hampers", "hampers", true)).statusCode()).isEqualTo(201);

        HttpResponse<String> duplicate = admin.post("/api/v1/admin/categories", category("Gift hampers", "hampers", true));

        assertThat(duplicate.statusCode()).isEqualTo(409);
        assertThat(duplicate.body()).contains("Another category already uses the web address \\\"hampers\\\".");
    }

    @Test
    void invalidDetailsAreExplainedPerField() throws Exception {
        HttpResponse<String> invalid = admin.post("/api/v1/admin/categories", category(" ", "Not A Slug", true));

        assertThat(invalid.statusCode()).isEqualTo(400);
        assertThat(invalid.body()).contains("\"name\":\"Enter a name.\"", "\"slug\":\"" + Slugs.PATTERN_MESSAGE + "\"");
    }

    @Test
    void uploadsThatAreNotImagesAreRefused() throws Exception {
        String id = idOf(admin.post("/api/v1/admin/categories", category("Upload check", "", true)).body());

        HttpResponse<String> upload = admin.upload("/api/v1/admin/categories/" + id + "/image", "image",
                "notes.png", "image/png", "not really a picture".getBytes());

        assertThat(upload.statusCode()).isEqualTo(400);
        assertThat(upload.body()).contains("Please upload a JPEG or PNG image.");
    }

    @Test
    void adminArrangesTheCategoryOrder() throws Exception {
        admin.post("/api/v1/admin/categories", category("Order first", "", true));
        admin.post("/api/v1/admin/categories", category("Order second", "", true));
        List<String> ids = idsOf(admin.get("/api/v1/admin/categories").body());
        List<String> reversed = new ArrayList<>(ids);
        Collections.reverse(reversed);

        assertThat(admin.put("/api/v1/admin/categories/display-order", idList(reversed)).statusCode()).isEqualTo(204);
        assertThat(idsOf(admin.get("/api/v1/admin/categories").body())).isEqualTo(reversed);

        HttpResponse<String> incomplete = admin.put("/api/v1/admin/categories/display-order", idList(reversed.subList(1, reversed.size())));
        assertThat(incomplete.statusCode()).isEqualTo(409);
    }

    @Test
    void deletingACategoryAlsoRemovesItsImage() throws Exception {
        String id = idOf(admin.post("/api/v1/admin/categories", category("Short lived", "", true)).body());
        String imageUrl = textValue(admin.upload("/api/v1/admin/categories/" + id + "/image", "image",
                "photo.png", "image/png", png(40, 40)).body(), "imageUrl");

        assertThat(admin.delete("/api/v1/admin/categories/" + id).statusCode()).isEqualTo(204);

        assertThat(admin.get("/api/v1/admin/categories/" + id).statusCode()).isEqualTo(404);
        assertThat(shopper.getBytes(imageUrl).statusCode()).isEqualTo(404);
    }

    @Test
    void occasionsAreManagedAndShownInTheShop() throws Exception {
        HttpResponse<String> created = admin.post("/api/v1/admin/occasions",
                "{\"name\":\"Mother's Day\",\"slug\":\"\",\"icon\":\"FLOWER\",\"active\":true}");
        assertThat(created.statusCode()).isEqualTo(201);
        assertThat(created.body()).contains("\"slug\":\"mothers-day\"");
        String id = idOf(created.body());

        assertThat(shopper.get("/api/v1/occasions").body()).contains("\"slug\":\"mothers-day\"", "\"icon\":\"FLOWER\"");

        assertThat(admin.put("/api/v1/admin/occasions/" + id,
                "{\"name\":\"Mother's Day\",\"slug\":\"mothers-day\",\"icon\":\"FLOWER\",\"active\":false}").statusCode())
                .isEqualTo(200);
        assertThat(shopper.get("/api/v1/occasions").body()).doesNotContain("mothers-day");

        assertThat(admin.delete("/api/v1/admin/occasions/" + id).statusCode()).isEqualTo(204);
        assertThat(admin.get("/api/v1/admin/occasions").body()).doesNotContain("mothers-day");
    }

    @Test
    void shoppersCannotChangeTheCatalogue() throws Exception {
        assertThat(shopper.get("/api/v1/auth/csrf").statusCode()).isEqualTo(204);

        assertThat(shopper.post("/api/v1/admin/categories", category("Sneaky", "", true)).statusCode()).isEqualTo(401);
    }

    private static String category(String name, String slug, boolean active) {
        return """
                {"name":"%s","slug":"%s","tagline":"Ready to delight","description":"Wrapped with love.",
                 "icon":"RIBBON","showOnHomepage":true,"showInMenu":true,"active":%s}
                """.formatted(name, slug, active);
    }

    private static String idList(List<String> ids) {
        return "{\"ids\":[" + String.join(",", ids.stream().map(id -> "\"" + id + "\"").toList()) + "]}";
    }

    private static String idOf(String json) {
        return idsOf(json).getFirst();
    }

    private static List<String> idsOf(String json) {
        List<String> ids = new ArrayList<>();
        Matcher matcher = ID.matcher(json);
        while (matcher.find()) {
            ids.add(matcher.group(1));
        }
        return ids;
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
