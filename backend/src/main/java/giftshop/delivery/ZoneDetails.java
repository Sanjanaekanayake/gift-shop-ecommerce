package giftshop.delivery;

import java.math.BigDecimal;
import java.util.UUID;

/** A delivery area as checkout uses it: the name is copied onto the order, the fee goes into the total. */
public record ZoneDetails(UUID id, String name, BigDecimal fee, int leadTimeDays) {

    static ZoneDetails from(DeliveryZone zone) {
        return new ZoneDetails(zone.getId(), zone.getName(), zone.getFee(), zone.getLeadTimeDays());
    }
}
