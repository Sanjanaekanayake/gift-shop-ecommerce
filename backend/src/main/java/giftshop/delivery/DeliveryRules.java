package giftshop.delivery;

import java.time.LocalDate;
import java.time.ZonedDateTime;

/** Which dates and time windows can still be chosen, from the current Colombo time. No database access. */
final class DeliveryRules {

    /** How far ahead customers can choose a date. */
    static final int DAYS_AHEAD = 30;
    /** A same-day time window must start at least this many hours from now. */
    static final int SAME_DAY_NOTICE_HOURS = 2;

    private DeliveryRules() {
    }

    /**
     * The first date an order placed now can be delivered: the zone's lead time in days, plus one day
     * when the order comes in at or after the cut-off hour.
     */
    static LocalDate earliestDate(ZonedDateTime now, int leadTimeDays, int cutoffHour) {
        int days = leadTimeDays + (now.getHour() >= cutoffHour ? 1 : 0);
        return now.toLocalDate().plusDays(days);
    }

    static LocalDate latestDate(ZonedDateTime now) {
        return now.toLocalDate().plusDays(DAYS_AHEAD);
    }

    /** False for a window that has started (or starts too soon) when the delivery is today. */
    static boolean windowStillPossible(ZonedDateTime now, LocalDate date, DeliveryWindow window) {
        if (!date.equals(now.toLocalDate())) {
            return true;
        }
        if (window == DeliveryWindow.ANYTIME) {
            return true;
        }
        return window.startHour() >= now.getHour() + SAME_DAY_NOTICE_HOURS;
    }
}
