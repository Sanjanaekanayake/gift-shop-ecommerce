package giftshop.catalog.category;

import giftshop.catalog.CatalogIcon;
import giftshop.media.ImageUploads;

/** A visible category as the shop shows it. */
record CategoryResponse(
        String slug,
        String name,
        String tagline,
        String description,
        String imageUrl,
        CatalogIcon icon,
        boolean showOnHomepage,
        boolean showInMenu) {

    static CategoryResponse from(Category category) {
        return new CategoryResponse(category.getSlug(), category.getName(), category.getTagline(),
                category.getDescription(), ImageUploads.publicUrl(category.getImageKey()), category.getIcon(),
                category.isShowOnHomepage(), category.isShowInMenu());
    }
}
