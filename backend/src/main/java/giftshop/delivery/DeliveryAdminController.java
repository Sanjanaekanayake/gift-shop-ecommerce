package giftshop.delivery;

import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Delivery areas, days without delivery and bookings per time window, for the admin app. */
@RestController
@RequestMapping("/api/v1/admin/delivery")
class DeliveryAdminController {

    record ZoneResponse(UUID id, String name, BigDecimal fee, int leadTimeDays, boolean active) {

        static ZoneResponse from(DeliveryZone zone) {
            return new ZoneResponse(zone.getId(), zone.getName(), zone.getFee(), zone.getLeadTimeDays(), zone.isActive());
        }
    }

    record BlackoutDateResponse(LocalDate date, String reason) {

        static BlackoutDateResponse from(BlackoutDate blackoutDate) {
            return new BlackoutDateResponse(blackoutDate.getDate(), blackoutDate.getReason());
        }
    }

    private final DeliveryAdministration administration;

    DeliveryAdminController(DeliveryAdministration administration) {
        this.administration = administration;
    }

    @GetMapping("/zones")
    List<ZoneResponse> zones() {
        return administration.listZones().stream().map(ZoneResponse::from).toList();
    }

    @PostMapping("/zones")
    ResponseEntity<ZoneResponse> createZone(@Valid @RequestBody DeliveryZoneRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ZoneResponse.from(administration.createZone(request)));
    }

    @PutMapping("/zones/{id}")
    ZoneResponse updateZone(@PathVariable UUID id, @Valid @RequestBody DeliveryZoneRequest request) {
        return ZoneResponse.from(administration.updateZone(id, request));
    }

    @DeleteMapping("/zones/{id}")
    ResponseEntity<Void> deleteZone(@PathVariable UUID id) {
        administration.deleteZone(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/blackout-dates")
    List<BlackoutDateResponse> blackoutDates() {
        return administration.upcomingBlackoutDates().stream().map(BlackoutDateResponse::from).toList();
    }

    @PostMapping("/blackout-dates")
    ResponseEntity<BlackoutDateResponse> addBlackoutDate(@Valid @RequestBody BlackoutDateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(BlackoutDateResponse.from(administration.addBlackoutDate(request)));
    }

    @DeleteMapping("/blackout-dates/{date}")
    ResponseEntity<Void> removeBlackoutDate(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        administration.removeBlackoutDate(date);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/bookings")
    List<DeliveryAdministration.DayBookings> bookings() {
        return administration.upcomingBookings();
    }
}
