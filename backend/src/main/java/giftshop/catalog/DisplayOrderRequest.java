package giftshop.catalog;

import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

/** Every record's id, in the order the admin arranged them (first is shown first). */
public record DisplayOrderRequest(@NotNull List<@NotNull UUID> ids) {
}
