package giftshop.catalog.product;

import giftshop.catalog.DisplayOrderRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;
import java.util.UUID;

/** Product management for the admin app. Needs ROLE_ADMIN (see SecurityConfig). */
@RestController
@RequestMapping("/api/v1/admin/products")
class ProductAdminController {

    private final ProductAdministration administration;

    ProductAdminController(ProductAdministration administration) {
        this.administration = administration;
    }

    @GetMapping
    List<ProductAdminSummary> list() {
        return administration.listAll();
    }

    @GetMapping("/{id}")
    ProductAdminResponse get(@PathVariable UUID id) {
        return administration.get(id);
    }

    @PostMapping
    ResponseEntity<ProductAdminResponse> create(@Valid @RequestBody ProductRequest request) {
        ProductAdminResponse created = administration.create(request);
        return ResponseEntity
                .created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").build(created.id()))
                .body(created);
    }

    @PutMapping("/{id}")
    ProductAdminResponse update(@PathVariable UUID id, @Valid @RequestBody ProductRequest request) {
        return administration.update(id, request);
    }

    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(@PathVariable UUID id) {
        administration.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(path = "/{id}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ProductAdminResponse addImage(@PathVariable UUID id, @RequestPart("image") MultipartFile image) {
        return administration.addImage(id, image);
    }

    @DeleteMapping("/{id}/images/{imageId}")
    ProductAdminResponse removeImage(@PathVariable UUID id, @PathVariable UUID imageId) {
        return administration.removeImage(id, imageId);
    }

    @PutMapping("/{id}/images/display-order")
    ProductAdminResponse arrangeImages(@PathVariable UUID id, @Valid @RequestBody DisplayOrderRequest request) {
        return administration.arrangeImages(id, request.ids());
    }

    @GetMapping("/{id}/stock-movements")
    List<StockMovementResponse> stockHistory(@PathVariable UUID id) {
        return administration.stockHistory(id);
    }

    @PostMapping("/{id}/stock-movements")
    @ResponseStatus(HttpStatus.CREATED)
    StockMovementResponse recordStockMovement(@PathVariable UUID id, @Valid @RequestBody StockMovementRequest request) {
        return administration.recordStockMovement(id, request);
    }
}
