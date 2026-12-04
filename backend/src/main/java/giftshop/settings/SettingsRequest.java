package giftshop.settings;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** What the admin can change on the Settings page. */
record SettingsRequest(
        @NotNull(message = "Enter the gift wrapping fee (0 for free).")
        @DecimalMin(value = "0", message = "The fee cannot be negative.")
        @Digits(integer = 8, fraction = 2, message = "Use at most 2 decimals.")
        BigDecimal giftWrapFee,

        @NotNull(message = "Enter an amount (0 means delivery is never free).")
        @DecimalMin(value = "0", message = "The amount cannot be negative.")
        @Digits(integer = 8, fraction = 2, message = "Use at most 2 decimals.")
        BigDecimal freeDeliveryThreshold,

        @NotNull(message = "Choose the cut-off hour.")
        @Min(value = 0, message = "Use an hour from 0 to 23.")
        @Max(value = 23, message = "Use an hour from 0 to 23.")
        Integer orderCutoffHour,

        @NotNull(message = "Enter a number (0 for no limit).")
        @Min(value = 0, message = "Cannot be negative.")
        @Max(value = 1000, message = "Use at most 1000.")
        Integer ordersPerDeliveryWindow,

        boolean cashOnDeliveryEnabled) {
}
