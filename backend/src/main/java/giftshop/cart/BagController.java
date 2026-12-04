package giftshop.cart;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.UUID;

/** The shopper's bag. Guests are recognised by the HttpOnly bag cookie, set when they add the first gift. */
@RestController
@RequestMapping("/api/v1/bag")
class BagController {

    static final String COOKIE = Bags.COOKIE;

    record AddRequest(
            @NotBlank(message = "Choose a gift.") String productSlug,
            @Min(value = 1, message = "Choose at least 1.") @Max(value = Bags.MAX_QUANTITY, message = "You can order up to 20 of one gift.")
            int quantity) {
    }

    record QuantityRequest(
            @Min(value = 1, message = "Choose at least 1.") @Max(value = Bags.MAX_QUANTITY, message = "You can order up to 20 of one gift.")
            int quantity) {
    }

    private final Bags bags;
    private final boolean secureCookie;

    BagController(Bags bags, @Value("${server.servlet.session.cookie.secure:false}") boolean secureCookie) {
        this.bags = bags;
        this.secureCookie = secureCookie;
    }

    @GetMapping
    BagResponse view(@CookieValue(name = COOKIE, required = false) String token) {
        return bags.view(token);
    }

    @PostMapping("/items")
    BagResponse add(@CookieValue(name = COOKIE, required = false) String token, @Valid @RequestBody AddRequest request,
            HttpServletResponse response) {
        Bags.Changed changed = bags.add(token, request.productSlug(), request.quantity());
        if (changed.newToken() != null) {
            response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(COOKIE, changed.newToken())
                    .httpOnly(true)
                    .secure(secureCookie)
                    .sameSite("Lax")
                    .path("/api/")
                    .maxAge(Bags.KEPT_FOR.plus(Duration.ofDays(1)))
                    .build().toString());
        }
        return changed.bag();
    }

    @PutMapping("/items/{lineId}")
    BagResponse changeQuantity(@CookieValue(name = COOKIE, required = false) String token, @PathVariable UUID lineId,
            @Valid @RequestBody QuantityRequest request) {
        return bags.changeQuantity(token, lineId, request.quantity());
    }

    @DeleteMapping("/items/{lineId}")
    BagResponse remove(@CookieValue(name = COOKIE, required = false) String token, @PathVariable UUID lineId) {
        return bags.remove(token, lineId);
    }
}
