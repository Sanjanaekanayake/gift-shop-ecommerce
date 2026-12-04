package giftshop.delivery;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** Delivery choices for the checkout page. */
@RestController
@RequestMapping("/api/v1/delivery")
class DeliveryController {

    private final DeliveryPlanner planner;

    DeliveryController(DeliveryPlanner planner) {
        this.planner = planner;
    }

    @GetMapping("/zones")
    List<ZoneDetails> zones() {
        return planner.activeZones();
    }

    @GetMapping("/dates")
    List<DeliveryPlanner.DeliveryDay> dates(@RequestParam UUID zoneId) {
        return planner.availableDays(zoneId);
    }
}
