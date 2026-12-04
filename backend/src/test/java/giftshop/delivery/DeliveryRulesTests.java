package giftshop.delivery;

import giftshop.common.time.ShopTime;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.ZonedDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class DeliveryRulesTests {

    private static ZonedDateTime colombo(int hour, int minute) {
        return ZonedDateTime.of(2026, 12, 4, hour, minute, 0, 0, ShopTime.ZONE);
    }

    @Test
    void ordersBeforeTheCutOffNeedOnlyTheLeadTime() {
        assertThat(DeliveryRules.earliestDate(colombo(13, 59), 1, 14)).isEqualTo(LocalDate.of(2026, 12, 5));
        assertThat(DeliveryRules.earliestDate(colombo(9, 0), 0, 14)).isEqualTo(LocalDate.of(2026, 12, 4));
    }

    @Test
    void ordersFromTheCutOffHourCountAsNextDaysOrders() {
        assertThat(DeliveryRules.earliestDate(colombo(14, 0), 1, 14)).isEqualTo(LocalDate.of(2026, 12, 6));
        assertThat(DeliveryRules.earliestDate(colombo(20, 0), 0, 14)).isEqualTo(LocalDate.of(2026, 12, 5));
    }

    @Test
    void sameDayWindowsNeedTwoHoursNotice() {
        LocalDate today = LocalDate.of(2026, 12, 4);
        assertThat(DeliveryRules.windowStillPossible(colombo(10, 0), today, DeliveryWindow.AFTERNOON)).isTrue();
        assertThat(DeliveryRules.windowStillPossible(colombo(11, 0), today, DeliveryWindow.AFTERNOON)).isFalse();
        assertThat(DeliveryRules.windowStillPossible(colombo(11, 0), today, DeliveryWindow.MORNING)).isFalse();
        assertThat(DeliveryRules.windowStillPossible(colombo(11, 0), today, DeliveryWindow.ANYTIME)).isTrue();
        assertThat(DeliveryRules.windowStillPossible(colombo(23, 0), today.plusDays(1), DeliveryWindow.MORNING)).isTrue();
    }

    @Test
    void customersCanChooseUpToThirtyDaysAhead() {
        assertThat(DeliveryRules.latestDate(colombo(9, 0))).isEqualTo(LocalDate.of(2027, 1, 3));
    }
}
