package giftshop.identity;

import giftshop.TestBrowser;
import giftshop.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.io.IOException;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Admin sign-in end to end over real HTTP: session cookie, CSRF cookie/header,
 * role checks and the initial admin created from configuration.
 * Needs Docker (Testcontainers), so it runs in CI and is skipped locally without Docker.
 */
@Testcontainers(disabledWithoutDocker = true)
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "giftshop.initial-admin.email=Owner@Example.com",
        "giftshop.initial-admin.password=" + AdminSignInFlowTests.ADMIN_PASSWORD,
        "giftshop.initial-admin.first-name=Owner"})
class AdminSignInFlowTests {

    static final String ADMIN_PASSWORD = "correct-horse-battery";
    private static final String OTHER_PASSWORD = "another-long-password";

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    PasswordEncoder passwordEncoder;

    @BeforeEach
    void createOtherAccounts() {
        String hash = passwordEncoder.encode(OTHER_PASSWORD);
        jdbc.update("""
                INSERT INTO users (email, password_hash, first_name, role, status)
                VALUES ('customer@example.com', ?, 'Casey', 'CUSTOMER', 'ACTIVE'),
                       ('former.admin@example.com', ?, 'Former', 'ADMIN', 'DISABLED')
                ON CONFLICT DO NOTHING
                """, hash, hash);
    }

    @Test
    void initialAdminIsCreatedFromConfigurationWithHashedPassword() {
        String storedHash = jdbc.queryForObject(
                "SELECT password_hash FROM users WHERE email = 'owner@example.com' AND role = 'ADMIN'", String.class);

        assertThat(storedHash).startsWith("{bcrypt}").doesNotContain(ADMIN_PASSWORD);
    }

    @Test
    void adminSignsInUsesAdminApiAndSignsOut() throws Exception {
        TestBrowser browser = browserWithCsrfCookie();

        HttpResponse<String> login = browser.post("/api/v1/auth/login", credentials("OWNER@example.com", ADMIN_PASSWORD));
        assertThat(login.statusCode()).isEqualTo(200);
        assertThat(login.body()).contains("\"role\":\"ADMIN\"", "\"firstName\":\"Owner\"").doesNotContain("password");

        HttpResponse<String> me = browser.get("/api/v1/auth/me");
        assertThat(me.statusCode()).isEqualTo(200);
        assertThat(me.body()).contains("owner@example.com");

        assertThat(browser.get("/api/v1/admin/categories").statusCode()).isEqualTo(200);

        assertThat(browser.post("/api/v1/auth/logout", "").statusCode()).isEqualTo(204);
        assertThat(browser.get("/api/v1/auth/me").statusCode()).isEqualTo(401);
    }

    @Test
    void wrongPasswordIsRejectedWithAGenericMessage() throws Exception {
        TestBrowser browser = browserWithCsrfCookie();

        HttpResponse<String> login = browser.post("/api/v1/auth/login", credentials("owner@example.com", "wrong-password"));

        assertThat(login.statusCode()).isEqualTo(401);
        assertThat(login.body()).contains("Email or password is incorrect.");
        assertThat(browser.get("/api/v1/auth/me").statusCode()).isEqualTo(401);
    }

    @Test
    void unknownEmailGetsTheSameAnswerAsAWrongPassword() throws Exception {
        TestBrowser browser = browserWithCsrfCookie();

        HttpResponse<String> login = browser.post("/api/v1/auth/login", credentials("nobody@example.com", ADMIN_PASSWORD));

        assertThat(login.statusCode()).isEqualTo(401);
        assertThat(login.body()).contains("Email or password is incorrect.");
    }

    @Test
    void disabledAccountCannotSignIn() throws Exception {
        TestBrowser browser = browserWithCsrfCookie();

        HttpResponse<String> login = browser.post("/api/v1/auth/login", credentials("former.admin@example.com", OTHER_PASSWORD));

        assertThat(login.statusCode()).isEqualTo(401);
        assertThat(login.body()).contains("Email or password is incorrect.");
    }

    @Test
    void signInWithoutCsrfTokenIsRefused() throws Exception {
        TestBrowser browser = new TestBrowser(port);

        assertThat(browser.post("/api/v1/auth/login", credentials("owner@example.com", ADMIN_PASSWORD)).statusCode())
                .isEqualTo(403);
    }

    @Test
    void adminApiNeedsASignedInUser() throws Exception {
        assertThat(new TestBrowser(port).get("/api/v1/admin/categories").statusCode()).isEqualTo(401);
    }

    @Test
    void customerCannotUseTheAdminApi() throws Exception {
        TestBrowser customer = new TestBrowser(port).signIn("customer@example.com", OTHER_PASSWORD);

        assertThat(customer.get("/api/v1/admin/categories").statusCode()).isEqualTo(403);
    }

    @Test
    void repeatedFailuresAreRateLimited() throws Exception {
        TestBrowser browser = browserWithCsrfCookie();
        String guess = credentials("rate.limited@example.com", "guess-password");

        for (int attempt = 0; attempt < 5; attempt++) {
            assertThat(browser.post("/api/v1/auth/login", guess).statusCode()).isEqualTo(401);
        }
        HttpResponse<String> blocked = browser.post("/api/v1/auth/login", guess);

        assertThat(blocked.statusCode()).isEqualTo(429);
        assertThat(blocked.headers().firstValue("Retry-After")).isPresent();
    }

    private TestBrowser browserWithCsrfCookie() throws IOException, InterruptedException {
        TestBrowser browser = new TestBrowser(port);
        assertThat(browser.get("/api/v1/auth/csrf").statusCode()).isEqualTo(204);
        return browser;
    }

    private static String credentials(String email, String password) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
    }
}
