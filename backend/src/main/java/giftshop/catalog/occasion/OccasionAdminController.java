package giftshop.catalog.occasion;

import giftshop.catalog.DisplayOrderRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;
import java.util.UUID;

/** Occasion management for the admin app. Needs ROLE_ADMIN (see SecurityConfig). */
@RestController
@RequestMapping("/api/v1/admin/occasions")
class OccasionAdminController {

    private final OccasionAdministration administration;

    OccasionAdminController(OccasionAdministration administration) {
        this.administration = administration;
    }

    @GetMapping
    List<OccasionAdminResponse> list() {
        return administration.listAll().stream().map(OccasionAdminResponse::from).toList();
    }

    @GetMapping("/{id}")
    OccasionAdminResponse get(@PathVariable UUID id) {
        return OccasionAdminResponse.from(administration.get(id));
    }

    @PostMapping
    ResponseEntity<OccasionAdminResponse> create(@Valid @RequestBody OccasionRequest request) {
        Occasion created = administration.create(request);
        return ResponseEntity
                .created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").build(created.getId()))
                .body(OccasionAdminResponse.from(created));
    }

    @PutMapping("/{id}")
    OccasionAdminResponse update(@PathVariable UUID id, @Valid @RequestBody OccasionRequest request) {
        return OccasionAdminResponse.from(administration.update(id, request));
    }

    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(@PathVariable UUID id) {
        administration.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/display-order")
    ResponseEntity<Void> arrange(@Valid @RequestBody DisplayOrderRequest request) {
        administration.arrange(request.ids());
        return ResponseEntity.noContent().build();
    }
}
