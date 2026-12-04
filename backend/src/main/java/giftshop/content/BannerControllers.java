package giftshop.content;

import giftshop.media.ImageUploads;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Banners: the ones showing now for the shop, and their management for the admin app. */
@RestController
class BannerControllers {

    /** A banner as the shop shows it. */
    record ShopBanner(Banner.Placement placement, String eyebrow, String title, String highlight, String subtitle,
            String buttonLabel, String link, String imageUrl) {

        static ShopBanner from(Banner banner) {
            return new ShopBanner(banner.getPlacement(), banner.getEyebrow(), banner.getTitle(), banner.getHighlight(),
                    banner.getSubtitle(), banner.getButtonLabel(), banner.getLink(), ImageUploads.publicUrl(banner.getImageKey()));
        }
    }

    record AdminBanner(UUID id, Banner.Placement placement, String eyebrow, String title, String highlight,
            String subtitle, String buttonLabel, String link, String imageUrl, Instant startsAt, Instant endsAt,
            boolean active, boolean showingNow) {

        static AdminBanner from(Banner banner, Instant now) {
            return new AdminBanner(banner.getId(), banner.getPlacement(), banner.getEyebrow(), banner.getTitle(),
                    banner.getHighlight(), banner.getSubtitle(), banner.getButtonLabel(), banner.getLink(),
                    ImageUploads.publicUrl(banner.getImageKey()), banner.getStartsAt(), banner.getEndsAt(),
                    banner.isActive(), banner.isShowingAt(now));
        }
    }

    record ArrangeRequest(@NotNull List<UUID> ids) {
    }

    private final BannerAdministration administration;
    private final java.time.Clock clock;

    BannerControllers(BannerAdministration administration, java.time.Clock clock) {
        this.administration = administration;
        this.clock = clock;
    }

    @GetMapping("/api/v1/banners")
    List<ShopBanner> showingNow() {
        return administration.showingNow().stream().map(ShopBanner::from).toList();
    }

    @GetMapping("/api/v1/admin/banners")
    List<AdminBanner> list() {
        Instant now = clock.instant();
        return administration.listAll().stream().map(banner -> AdminBanner.from(banner, now)).toList();
    }

    @GetMapping("/api/v1/admin/banners/{id}")
    AdminBanner get(@PathVariable UUID id) {
        return AdminBanner.from(administration.get(id), clock.instant());
    }

    @PostMapping("/api/v1/admin/banners")
    ResponseEntity<AdminBanner> create(@Valid @RequestBody BannerRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(AdminBanner.from(administration.create(request), clock.instant()));
    }

    @PutMapping("/api/v1/admin/banners/{id}")
    AdminBanner update(@PathVariable UUID id, @Valid @RequestBody BannerRequest request) {
        return AdminBanner.from(administration.update(id, request), clock.instant());
    }

    @DeleteMapping("/api/v1/admin/banners/{id}")
    ResponseEntity<Void> delete(@PathVariable UUID id) {
        administration.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/v1/admin/banners/{id}/image")
    AdminBanner replaceImage(@PathVariable UUID id, @RequestParam("image") MultipartFile image) {
        return AdminBanner.from(administration.replaceImage(id, image), clock.instant());
    }

    @DeleteMapping("/api/v1/admin/banners/{id}/image")
    AdminBanner removeImage(@PathVariable UUID id) {
        return AdminBanner.from(administration.removeImage(id), clock.instant());
    }

    @PutMapping("/api/v1/admin/banners/display-order")
    ResponseEntity<Void> arrange(@Valid @RequestBody ArrangeRequest request) {
        administration.arrange(request.ids());
        return ResponseEntity.noContent().build();
    }
}
