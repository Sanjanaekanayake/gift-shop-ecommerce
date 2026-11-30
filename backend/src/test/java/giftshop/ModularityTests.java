package giftshop;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/** Fails the build if a module reaches into another module's internals. */
class ModularityTests {

	@Test
	void verifiesModuleStructure() {
		ApplicationModules.of(GiftShopApplication.class).verify();
	}

}
