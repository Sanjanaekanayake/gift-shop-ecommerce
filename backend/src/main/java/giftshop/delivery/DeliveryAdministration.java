package giftshop.delivery;

import giftshop.common.time.ShopTime;
import giftshop.common.web.ConflictException;
import giftshop.common.web.InvalidFieldException;
import giftshop.common.web.NotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Admin changes to delivery areas and days without delivery, and the booking overview. */
@Service
@Transactional
class DeliveryAdministration {

    private static final Logger log = LoggerFactory.getLogger(DeliveryAdministration.class);
    static final int BOOKING_DAYS_SHOWN = 14;

    /** How many orders are booked per time window on one day. */
    record DayBookings(LocalDate date, Map<DeliveryWindow, Integer> booked) {
    }

    private final DeliveryZoneRepository zones;
    private final BlackoutDateRepository blackoutDates;
    private final DeliveryPlanner planner;
    private final Clock clock;

    DeliveryAdministration(DeliveryZoneRepository zones, BlackoutDateRepository blackoutDates, DeliveryPlanner planner,
            Clock clock) {
        this.zones = zones;
        this.blackoutDates = blackoutDates;
        this.planner = planner;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    List<DeliveryZone> listZones() {
        return zones.findAllByOrderByDisplayOrderAscNameAsc();
    }

    DeliveryZone createZone(DeliveryZoneRequest request) {
        if (zones.existsByNameIgnoreCase(request.name().trim())) {
            throw new InvalidFieldException("name", "There is already an area with this name.");
        }
        DeliveryZone zone = zones.save(DeliveryZone.create(request, zones.findHighestDisplayOrder() + 1));
        log.info("Created delivery area {}", zone.getId());
        return zone;
    }

    DeliveryZone updateZone(UUID id, DeliveryZoneRequest request) {
        DeliveryZone zone = zones.findById(id).orElseThrow(() -> new NotFoundException("This delivery area no longer exists."));
        if (zones.existsByNameIgnoreCaseAndIdNot(request.name().trim(), id)) {
            throw new InvalidFieldException("name", "There is already an area with this name.");
        }
        zone.applyDetails(request);
        log.info("Updated delivery area {}", id);
        return zone;
    }

    void deleteZone(UUID id) {
        DeliveryZone zone = zones.findById(id).orElseThrow(() -> new NotFoundException("This delivery area no longer exists."));
        if (zones.isInUse(id)) {
            throw new ConflictException("Orders were delivered to this area, so it cannot be deleted. Switch it off instead.");
        }
        zones.delete(zone);
        log.info("Deleted delivery area {}", id);
    }

    @Transactional(readOnly = true)
    List<BlackoutDate> upcomingBlackoutDates() {
        return blackoutDates.findByDateGreaterThanEqualOrderByDateAsc(ShopTime.today(clock));
    }

    BlackoutDate addBlackoutDate(BlackoutDateRequest request) {
        if (request.date().isBefore(ShopTime.today(clock))) {
            throw new InvalidFieldException("date", "Choose today or a later date.");
        }
        if (blackoutDates.existsById(request.date())) {
            throw new InvalidFieldException("date", "This day is already closed for delivery.");
        }
        String reason = request.reason() == null || request.reason().isBlank() ? null : request.reason().trim();
        return blackoutDates.save(new BlackoutDate(request.date(), reason));
    }

    void removeBlackoutDate(LocalDate date) {
        blackoutDates.deleteById(date);
    }

    @Transactional(readOnly = true)
    List<DayBookings> upcomingBookings() {
        LocalDate first = ShopTime.today(clock);
        LocalDate last = first.plusDays(BOOKING_DAYS_SHOWN - 1);
        Map<String, Integer> booked = planner.bookedBetween(first, last);
        List<DayBookings> days = new ArrayList<>();
        for (LocalDate date = first; !date.isAfter(last); date = date.plusDays(1)) {
            Map<DeliveryWindow, Integer> perWindow = new java.util.EnumMap<>(DeliveryWindow.class);
            for (DeliveryWindow window : DeliveryWindow.values()) {
                perWindow.put(window, booked.getOrDefault(DeliveryPlanner.slotKey(date, window), 0));
            }
            days.add(new DayBookings(date, perWindow));
        }
        return days;
    }
}
