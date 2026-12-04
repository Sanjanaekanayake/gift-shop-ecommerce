package giftshop.delivery;

import giftshop.common.time.ShopTime;
import giftshop.common.web.ConflictException;
import giftshop.common.web.InvalidFieldException;
import giftshop.settings.ShopRules;
import giftshop.settings.StoreSettings;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The delivery module's entry point for checkout: delivery areas, the dates and time windows a customer
 * can choose, and booking a place in a time window when an order is placed.
 */
@Service
@Transactional(readOnly = true)
public class DeliveryPlanner {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEEE d MMMM");

    /** A date a customer can choose and its time windows. */
    public record DeliveryDay(LocalDate date, List<WindowChoice> windows) {
    }

    /** available is false when the window is fully booked or has already started. */
    public record WindowChoice(DeliveryWindow window, String label, boolean available) {
    }

    private final DeliveryZoneRepository zones;
    private final BlackoutDateRepository blackoutDates;
    private final StoreSettings settings;
    private final EntityManager entityManager;
    private final Clock clock;

    DeliveryPlanner(DeliveryZoneRepository zones, BlackoutDateRepository blackoutDates, StoreSettings settings,
            EntityManager entityManager, Clock clock) {
        this.zones = zones;
        this.blackoutDates = blackoutDates;
        this.settings = settings;
        this.entityManager = entityManager;
        this.clock = clock;
    }

    public List<ZoneDetails> activeZones() {
        return zones.findByActiveTrueOrderByDisplayOrderAscNameAsc().stream().map(ZoneDetails::from).toList();
    }

    /** An active delivery area, or a field error for the checkout form. */
    public ZoneDetails zone(UUID zoneId) {
        return zoneOrRefuse(zoneId);
    }

    /** The dates (and their time windows) an order placed now can be delivered on, for the zone. */
    public List<DeliveryDay> availableDays(UUID zoneId) {
        ZoneDetails zone = zoneOrRefuse(zoneId);
        ShopRules rules = settings.current();
        ZonedDateTime now = ShopTime.now(clock);
        LocalDate first = DeliveryRules.earliestDate(now, zone.leadTimeDays(), rules.orderCutoffHour());
        LocalDate last = DeliveryRules.latestDate(now);
        if (first.isAfter(last)) {
            return List.of();
        }
        Set<LocalDate> closed = blackoutDates.findByDateBetween(first, last).stream()
                .map(BlackoutDate::getDate).collect(Collectors.toSet());
        Map<String, Integer> booked = bookedBetween(first, last);
        int limit = rules.ordersPerDeliveryWindow();

        List<DeliveryDay> days = new ArrayList<>();
        for (LocalDate date = first; !date.isAfter(last); date = date.plusDays(1)) {
            if (closed.contains(date)) {
                continue;
            }
            LocalDate day = date;
            List<WindowChoice> windows = Arrays.stream(DeliveryWindow.values())
                    .map(window -> new WindowChoice(window, window.label(),
                            DeliveryRules.windowStillPossible(now, day, window)
                                    && (limit == 0 || booked.getOrDefault(slotKey(day, window), 0) < limit)))
                    .toList();
            if (windows.stream().anyMatch(WindowChoice::available)) {
                days.add(new DeliveryDay(date, windows));
            }
        }
        return days;
    }

    /**
     * Checks the chosen date and window against the delivery rules and takes one place in the window.
     * Runs inside the order's transaction: if the order fails, the place is given back by the rollback.
     *
     * @throws InvalidFieldException when the date or window cannot be chosen
     * @throws ConflictException     when the window was fully booked meanwhile
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public ZoneDetails book(UUID zoneId, LocalDate date, DeliveryWindow window) {
        ZoneDetails zone = zoneOrRefuse(zoneId);
        if (date == null) {
            throw new InvalidFieldException("deliveryDate", "Choose a delivery date.");
        }
        if (window == null) {
            throw new InvalidFieldException("deliveryWindow", "Choose a delivery time.");
        }
        ShopRules rules = settings.current();
        ZonedDateTime now = ShopTime.now(clock);
        LocalDate first = DeliveryRules.earliestDate(now, zone.leadTimeDays(), rules.orderCutoffHour());
        if (date.isBefore(first)) {
            throw new InvalidFieldException("deliveryDate",
                    "The earliest delivery to " + zone.name() + " is " + DAY.format(first) + ".");
        }
        if (date.isAfter(DeliveryRules.latestDate(now))) {
            throw new InvalidFieldException("deliveryDate",
                    "Please choose a date within the next " + DeliveryRules.DAYS_AHEAD + " days.");
        }
        if (blackoutDates.existsById(date)) {
            throw new InvalidFieldException("deliveryDate", "We don't deliver on " + DAY.format(date) + ". Please choose another day.");
        }
        if (!DeliveryRules.windowStillPossible(now, date, window)) {
            throw new InvalidFieldException("deliveryWindow", "That time has passed for today. Please choose a later time.");
        }
        int limit = rules.ordersPerDeliveryWindow();
        // One statement, so two orders at the same moment cannot both take the last place.
        int taken = entityManager.createNativeQuery("""
                        insert into delivery_slot_bookings (delivery_date, delivery_window, booked) values (:date, :window, 1)
                        on conflict (delivery_date, delivery_window) do update
                            set booked = delivery_slot_bookings.booked + 1
                            where :limit = 0 or delivery_slot_bookings.booked < :limit
                        """)
                .setParameter("date", date)
                .setParameter("window", window.name())
                .setParameter("limit", limit)
                .executeUpdate();
        if (taken == 0) {
            throw new ConflictException("The " + window.label().toLowerCase() + " delivery on " + DAY.format(date)
                    + " is fully booked. Please choose another time.");
        }
        return zone;
    }

    /** Gives a cancelled order's place back. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void release(LocalDate date, DeliveryWindow window) {
        if (date == null || window == null) {
            return;
        }
        entityManager.createNativeQuery("""
                        update delivery_slot_bookings set booked = booked - 1
                        where delivery_date = :date and delivery_window = :window and booked > 0
                        """)
                .setParameter("date", date)
                .setParameter("window", window.name())
                .executeUpdate();
    }

    /** Booked orders per "date|window" from first to last (inclusive). */
    Map<String, Integer> bookedBetween(LocalDate first, LocalDate last) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                        select delivery_date, delivery_window, booked from delivery_slot_bookings
                        where delivery_date between :first and :last
                        """)
                .setParameter("first", first)
                .setParameter("last", last)
                .getResultList();
        Map<String, Integer> booked = new HashMap<>();
        for (Object[] row : rows) {
            LocalDate date = row[0] instanceof java.sql.Date sqlDate ? sqlDate.toLocalDate() : (LocalDate) row[0];
            booked.put(slotKey(date, DeliveryWindow.valueOf((String) row[1])), ((Number) row[2]).intValue());
        }
        return booked;
    }

    static String slotKey(LocalDate date, DeliveryWindow window) {
        return date + "|" + window.name();
    }

    private ZoneDetails zoneOrRefuse(UUID zoneId) {
        if (zoneId == null) {
            throw new InvalidFieldException("zoneId", "Choose a delivery area.");
        }
        return zones.findById(zoneId)
                .filter(DeliveryZone::isActive)
                .map(ZoneDetails::from)
                .orElseThrow(() -> new InvalidFieldException("zoneId", "We don't deliver to that area. Please choose another."));
    }
}
