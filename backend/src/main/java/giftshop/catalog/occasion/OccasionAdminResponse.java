package giftshop.catalog.occasion;

import giftshop.catalog.CatalogIcon;

import java.time.Instant;
import java.util.UUID;

/** An occasion as the admin app shows it, including hidden ones. */
record OccasionAdminResponse(UUID id, String name, String slug, CatalogIcon icon, int displayOrder, boolean active,
                             Instant updatedAt) {

    static OccasionAdminResponse from(Occasion occasion) {
        return new OccasionAdminResponse(occasion.getId(), occasion.getName(), occasion.getSlug(), occasion.getIcon(),
                occasion.getDisplayOrder(), occasion.isActive(), occasion.getUpdatedAt());
    }
}
