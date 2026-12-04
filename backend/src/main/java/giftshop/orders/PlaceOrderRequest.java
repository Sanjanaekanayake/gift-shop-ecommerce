package giftshop.orders;

import giftshop.delivery.DeliveryWindow;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * The checkout form. Prices are not part of it: the server works them out again, and
 * {@code expectedTotal} (the total the customer saw) only checks that nothing changed meanwhile.
 */
record PlaceOrderRequest(
        @NotBlank(message = "Enter your name.") @Size(max = 120, message = "Use at most 120 characters.")
        String buyerName,

        @NotBlank(message = "Enter your email address.") @Email(message = "Enter a valid email address.")
        @Size(max = 254, message = "Use at most 254 characters.")
        String buyerEmail,

        @NotBlank(message = "Enter your phone number.")
        String buyerPhone,

        @NotBlank(message = "Enter who the gift is for.") @Size(max = 120, message = "Use at most 120 characters.")
        String recipientName,

        @NotBlank(message = "Enter the recipient's phone number.")
        String recipientPhone,

        @NotBlank(message = "Enter the address.") @Size(max = 160, message = "Use at most 160 characters.")
        String addressLine1,

        @Size(max = 160, message = "Use at most 160 characters.")
        String addressLine2,

        @NotBlank(message = "Enter the city or town.") @Size(max = 80, message = "Use at most 80 characters.")
        String city,

        @Size(max = 160, message = "Use at most 160 characters.")
        String landmark,

        @NotNull(message = "Choose a delivery area.")
        UUID zoneId,

        @NotNull(message = "Choose a delivery date.")
        LocalDate deliveryDate,

        @NotNull(message = "Choose a delivery time.")
        DeliveryWindow deliveryWindow,

        @Size(max = 255, message = "Use at most 255 characters.")
        String deliveryNotes,

        boolean giftWrap,

        @Size(max = 150, message = "Use at most 150 characters.")
        String giftMessage,

        boolean hidePrices,

        @NotNull(message = "Please review your order again.")
        BigDecimal expectedTotal) {
}
