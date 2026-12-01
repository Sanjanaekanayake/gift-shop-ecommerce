package giftshop.catalog.occasion;

import giftshop.catalog.CatalogIcon;

/** A visible occasion as the shop shows it. */
record OccasionResponse(String slug, String name, CatalogIcon icon) {

    static OccasionResponse from(Occasion occasion) {
        return new OccasionResponse(occasion.getSlug(), occasion.getName(), occasion.getIcon());
    }
}
