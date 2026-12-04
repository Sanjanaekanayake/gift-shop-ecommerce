package giftshop.settings;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Reads and changes the shop's rules (store_settings). Read on every quote, so changes apply at once. */
@Service
@Transactional(readOnly = true)
public class StoreSettings {

    static final String GIFT_WRAP_FEE = "gift_wrap_fee";
    static final String FREE_DELIVERY_THRESHOLD = "free_delivery_threshold";
    static final String GIFT_MESSAGE_MAX_LENGTH = "gift_message_max_length";
    static final String ORDER_CUTOFF_HOUR = "order_cutoff_hour";
    static final String ORDERS_PER_DELIVERY_WINDOW = "orders_per_delivery_window";
    static final String COD_ENABLED = "cod_enabled";

    private static final Logger log = LoggerFactory.getLogger(StoreSettings.class);

    private final StoreSettingRepository settings;

    StoreSettings(StoreSettingRepository settings) {
        this.settings = settings;
    }

    public ShopRules current() {
        Map<String, String> values = settings.findAll().stream()
                .collect(Collectors.toMap(StoreSetting::getKey, StoreSetting::getValue));
        return new ShopRules(
                money(values.get(GIFT_WRAP_FEE)),
                money(values.get(FREE_DELIVERY_THRESHOLD)),
                number(values.get(GIFT_MESSAGE_MAX_LENGTH), 150),
                number(values.get(ORDER_CUTOFF_HOUR), 14),
                number(values.get(ORDERS_PER_DELIVERY_WINDOW), 0),
                !"false".equalsIgnoreCase(values.get(COD_ENABLED)));
    }

    @Transactional
    ShopRules update(SettingsRequest request) {
        Map<String, StoreSetting> byKey = settings.findAll().stream()
                .collect(Collectors.toMap(StoreSetting::getKey, Function.identity()));
        put(byKey, GIFT_WRAP_FEE, request.giftWrapFee().setScale(2, RoundingMode.HALF_UP).toPlainString());
        put(byKey, FREE_DELIVERY_THRESHOLD, request.freeDeliveryThreshold().setScale(2, RoundingMode.HALF_UP).toPlainString());
        put(byKey, ORDER_CUTOFF_HOUR, request.orderCutoffHour().toString());
        put(byKey, ORDERS_PER_DELIVERY_WINDOW, request.ordersPerDeliveryWindow().toString());
        put(byKey, COD_ENABLED, Boolean.toString(request.cashOnDeliveryEnabled()));
        settings.flush();
        log.info("Updated shop settings");
        return current();
    }

    private void put(Map<String, StoreSetting> byKey, String key, String value) {
        StoreSetting setting = byKey.get(key);
        if (setting == null) {
            settings.save(new StoreSetting(key, value));
        } else {
            setting.setValue(value);
        }
    }

    private static BigDecimal money(String value) {
        try {
            return value == null ? BigDecimal.ZERO.setScale(2) : new BigDecimal(value.trim()).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException unreadable) {
            return BigDecimal.ZERO.setScale(2);
        }
    }

    private static int number(String value, int fallback) {
        try {
            return value == null ? fallback : Integer.parseInt(value.trim());
        } catch (NumberFormatException unreadable) {
            return fallback;
        }
    }
}
