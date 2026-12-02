package giftshop.catalog.product;

import giftshop.catalog.Slugs;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * What the admin enters for a product. An empty slug is made from the name and an empty SKU from the
 * slug. The opening stock is used only when the product is created; later changes go through the
 * stock ledger.
 */
record ProductRequest(
        @NotBlank(message = "Enter a name.")
        @Size(max = 160, message = "Use at most {max} characters.")
        String name,

        @Size(max = 100, message = "Use at most {max} characters.")
        @Pattern(regexp = Slugs.PATTERN_OR_EMPTY, message = Slugs.PATTERN_MESSAGE)
        String slug,

        @Size(max = 200, message = "Use at most {max} characters.")
        String shortDescription,

        @Size(max = 5000, message = "Use at most {max} characters.")
        String description,

        @Size(max = 80, message = "Use at most {max} characters.")
        String brand,

        @Size(max = 30, message = "Use at most {max} characters.")
        String tagLabel,

        @NotNull(message = "Choose a status.")
        ProductStatus status,

        boolean featured,
        boolean giftWrappable,
        boolean perishable,

        @NotNull(message = "Enter the price.")
        @DecimalMin(value = "0.00", message = "The price cannot be negative.")
        @Digits(integer = 10, fraction = 2, message = "Use rupees and at most 2 decimal places, e.g. 2450.00.")
        BigDecimal price,

        @DecimalMin(value = "0.01", message = "Leave it empty, or enter an amount above zero.")
        @Digits(integer = 10, fraction = 2, message = "Use rupees and at most 2 decimal places, e.g. 2950.00.")
        BigDecimal compareAtPrice,

        @Size(max = 60, message = "Use at most {max} characters.")
        @Pattern(regexp = "^$|^[A-Za-z0-9]+(-[A-Za-z0-9]+)*$", message = "Use letters, numbers and single hyphens, e.g. CHOC-BOX-12.")
        String sku,

        @Min(value = 1, message = "Enter a weight of at least 1 gram, or leave it empty.")
        @Max(value = 100_000, message = "Enter at most {value} grams.")
        Integer weightGrams,

        @Min(value = 0, message = "Cannot be negative.")
        @Max(value = 10_000, message = "Enter at most {value}.")
        int lowStockAlert,

        @Min(value = 0, message = "Cannot be negative.")
        @Max(value = 100_000, message = "Enter at most {value}.")
        Integer openingStock,

        @NotNull
        @Size(max = 20, message = "Choose at most {max} categories.")
        List<@NotNull UUID> categoryIds,

        @NotNull
        @Size(max = 20, message = "Choose at most {max} occasions.")
        List<@NotNull UUID> occasionIds) {
}
