package giftshop.catalog.category;

import giftshop.catalog.CatalogIcon;
import giftshop.catalog.Slugs;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** What the admin enters for a category. An empty slug is made from the name. */
record CategoryRequest(
        @NotBlank(message = "Enter a name.")
        @Size(max = 80, message = "Use at most {max} characters.")
        String name,

        @Size(max = 100, message = "Use at most {max} characters.")
        @Pattern(regexp = Slugs.PATTERN_OR_EMPTY, message = Slugs.PATTERN_MESSAGE)
        String slug,

        @Size(max = 120, message = "Use at most {max} characters.")
        String tagline,

        @Size(max = 2000, message = "Use at most {max} characters.")
        String description,

        CatalogIcon icon,
        boolean showOnHomepage,
        boolean showInMenu,
        boolean active) {
}
