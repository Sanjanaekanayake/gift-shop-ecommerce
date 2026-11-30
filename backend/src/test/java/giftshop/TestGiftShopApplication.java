package giftshop;

import org.springframework.boot.SpringApplication;

public class TestGiftShopApplication {

	public static void main(String[] args) {
		SpringApplication.from(GiftShopApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
