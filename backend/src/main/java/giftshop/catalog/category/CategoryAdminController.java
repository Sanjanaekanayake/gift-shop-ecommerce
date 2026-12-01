package giftshop.catalog.category;

import giftshop.catalog.DisplayOrderRequest;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;
import java.util.UUID;

/** Category management for the admin app. Needs ROLE_ADMIN (see SecurityConfig). */
@RestController
@RequestMapping("/api/v1/admin/categories")
class CategoryAdminController {

    private final CategoryAdministration administration;

    CategoryAdminController(CategoryAdministration administration) {
        this.administration = administration;
    }

    @GetMapping
    List<CategoryAdminResponse> list() {
        return administration.listAll().stream().map(CategoryAdminResponse::from).toList();
    }

    @GetMapping("/{id}")
    CategoryAdminResponse get(@PathVariable UUID id) {
        return CategoryAdminResponse.from(administration.get(id));
    }

    @PostMapping
    ResponseEntity<CategoryAdminResponse> create(@Valid @RequestBody CategoryRequest request) {
        Category created = administration.create(request);
        return ResponseEntity
                .created(ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").build(created.getId()))
                .body(CategoryAdminResponse.from(created));
    }

    @PutMapping("/{id}")
    CategoryAdminResponse update(@PathVariable UUID id, @Valid @RequestBody CategoryRequest request) {
        return CategoryAdminResponse.from(administration.update(id, request));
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

    @PostMapping(path = "/{id}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    CategoryAdminResponse replaceImage(@PathVariable UUID id, @RequestPart("image") MultipartFile image) {
        return CategoryAdminResponse.from(administration.replaceImage(id, image));
    }

    @DeleteMapping("/{id}/image")
    CategoryAdminResponse removeImage(@PathVariable UUID id) {
        return CategoryAdminResponse.from(administration.removeImage(id));
    }
}
