package giftshop.content;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * A home page banner: the big HERO at the top, or a smaller PROMO panel further down. It can be
 * scheduled (shown only between two moments) and switched off.
 */
@Entity
@Table(name = "banners")
class Banner {

    enum Placement { HERO, PROMO }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(length = 80)
    private String eyebrow;

    @Column(nullable = false, length = 120)
    private String title;

    /** Part of the title shown in rose italics, e.g. "smile." */
    @Column(length = 60)
    private String highlight;

    @Column(length = 255)
    private String subtitle;

    @Column(name = "cta_label", length = 40)
    private String buttonLabel;

    @Column(name = "target_url", length = 255)
    private String link;

    @Column(name = "desktop_image_key")
    private String imageKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Placement placement;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    @Column(name = "starts_at")
    private Instant startsAt;

    @Column(name = "ends_at")
    private Instant endsAt;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Banner() {
        // for JPA
    }

    static Banner create(BannerRequest request, int displayOrder) {
        Banner banner = new Banner();
        banner.displayOrder = displayOrder;
        banner.applyDetails(request);
        return banner;
    }

    void applyDetails(BannerRequest request) {
        this.placement = request.placement();
        this.eyebrow = blankToNull(request.eyebrow());
        this.title = request.title().trim();
        this.highlight = blankToNull(request.highlight());
        this.subtitle = blankToNull(request.subtitle());
        this.buttonLabel = blankToNull(request.buttonLabel());
        this.link = blankToNull(request.link());
        this.startsAt = request.startsAt();
        this.endsAt = request.endsAt();
        this.active = request.active();
    }

    /** @return the previous picture's key, to delete once the change is saved */
    String replaceImage(String newKey) {
        String previous = imageKey;
        imageKey = newKey;
        return previous;
    }

    void moveTo(int position) {
        displayOrder = position;
    }

    boolean isShowingAt(Instant moment) {
        return active && (startsAt == null || !moment.isBefore(startsAt)) && (endsAt == null || moment.isBefore(endsAt));
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    UUID getId() {
        return id;
    }

    String getEyebrow() {
        return eyebrow;
    }

    String getTitle() {
        return title;
    }

    String getHighlight() {
        return highlight;
    }

    String getSubtitle() {
        return subtitle;
    }

    String getButtonLabel() {
        return buttonLabel;
    }

    String getLink() {
        return link;
    }

    String getImageKey() {
        return imageKey;
    }

    Placement getPlacement() {
        return placement;
    }

    int getDisplayOrder() {
        return displayOrder;
    }

    Instant getStartsAt() {
        return startsAt;
    }

    Instant getEndsAt() {
        return endsAt;
    }

    boolean isActive() {
        return active;
    }
}
