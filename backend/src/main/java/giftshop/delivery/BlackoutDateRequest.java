package giftshop.delivery;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

record BlackoutDateRequest(
        @NotNull(message = "Choose a date.")
        LocalDate date,

        @Size(max = 120, message = "Use at most 120 characters.")
        String reason) {
}
