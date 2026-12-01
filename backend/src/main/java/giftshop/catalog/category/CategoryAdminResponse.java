package giftshop.catalog.category;

import giftshop.catalog.CatalogIcon;
import giftshop.media.ImageUploads;

import java.time.Instant;
import java.util.UUID;

/** A category as the admin app shows it, including hidden ones. */
record CategoryAdminResponse(
        UUID id,
        String name,
        String slug,
        String tagline,
        String description,
        String imageUrl,
        CatalogIcon icon,
        int displayOrder,
        boolean showOnHomepage,
        boolean showInMenu,
        boolean active,
        Instant updatedAt) {

    static CategoryAdminResponse from(Category category) {
        return new CategoryAdminResponse(category.getId(), category.getName(), category.getSlug(),
                category.getTagline(), category.getDescription(), ImageUploads.publicUrl(category.getImageKey()),
                category.getIcon(), category.getDisplayOrder(), category.isShowOnHomepage(), category.isShowInMenu(),
                category.isActive(), category.getUpdatedAt());
    }
}
