package giftshop.settings;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

/** The shop's rules: everything for the admin, and the fees shoppers see before checkout. */
@RestController
class SettingsController {

    /** What the bag page shows before a quote ("free delivery from ..."). */
    record ShopSettingsResponse(BigDecimal giftWrapFee, BigDecimal freeDeliveryThreshold, int giftMessageMaxLength,
            boolean orderingOpen) {
    }

    private final StoreSettings settings;

    SettingsController(StoreSettings settings) {
        this.settings = settings;
    }

    @GetMapping("/api/v1/shop-settings")
    ShopSettingsResponse forShoppers() {
        ShopRules rules = settings.current();
        return new ShopSettingsResponse(rules.giftWrapFee(), rules.freeDeliveryThreshold(), rules.giftMessageMaxLength(),
                rules.cashOnDeliveryEnabled());
    }

    @GetMapping("/api/v1/admin/settings")
    ShopRules forAdmin() {
        return settings.current();
    }

    @PutMapping("/api/v1/admin/settings")
    ShopRules update(@Valid @RequestBody SettingsRequest request) {
        return settings.update(request);
    }
}
