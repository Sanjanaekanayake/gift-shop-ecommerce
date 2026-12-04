package giftshop.content;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/** What the admin enters for a banner. startsAt / endsAt are optional (null = no limit). */
record BannerRequest(
        @NotNull(message = "Choose where the banner appears.")
        Banner.Placement placement,

        @Size(max = 80, message = "Use at most 80 characters.")
        String eyebrow,

        @NotBlank(message = "Enter a title.") @Size(max = 120, message = "Use at most 120 characters.")
        String title,

        @Size(max = 60, message = "Use at most 60 characters.")
        String highlight,

        @Size(max = 255, message = "Use at most 255 characters.")
        String subtitle,

        @Size(max = 40, message = "Use at most 40 characters.")
        String buttonLabel,

        @Size(max = 255, message = "Use at most 255 characters.")
        @Pattern(regexp = "^$|^/[^\\s]*$|^https://[^\\s]+$",
                message = "Use a shop address starting with / (e.g. /category/chocolates) or a full https:// link.")
        String link,

        Instant startsAt,

        Instant endsAt,

        boolean active) {
}
