package giftshop;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Starts the whole application against an empty PostgreSQL 16 container,
 * which proves every Flyway migration runs on a fresh database.
 * Skipped automatically when Docker is not available (local dev without Docker);
 * always runs in GitHub Actions CI.
 */
@Testcontainers(disabledWithoutDocker = true)
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class GiftShopApplicationTests {

	@Test
	void contextLoads() {
	}

}
