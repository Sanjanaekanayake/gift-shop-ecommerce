package giftshop.delivery;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

record DeliveryZoneRequest(
        @NotBlank(message = "Enter the area name.")
        @Size(max = 80, message = "Use at most 80 characters.")
        String name,

        @NotNull(message = "Enter the delivery fee (0 for free).")
        @DecimalMin(value = "0", message = "The fee cannot be negative.")
        @Digits(integer = 8, fraction = 2, message = "Use at most 2 decimals.")
        BigDecimal fee,

        @NotNull(message = "Enter how many days ahead orders are needed.")
        @Min(value = 0, message = "Use 0 for same-day delivery.")
        @Max(value = 30, message = "Use at most 30 days.")
        Integer leadTimeDays,

        boolean active) {
}
