package giftshop.common.time;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * The shop works on Colombo time: delivery dates, the order cut-off hour and "today" are all local.
 * Times are still stored in UTC.
 */
public final class ShopTime {

    public static final ZoneId ZONE = ZoneId.of("Asia/Colombo");

    private ShopTime() {
    }

    public static ZonedDateTime now(Clock clock) {
        return ZonedDateTime.now(clock.withZone(ZONE));
    }

    public static LocalDate today(Clock clock) {
        return LocalDate.now(clock.withZone(ZONE));
    }
}
