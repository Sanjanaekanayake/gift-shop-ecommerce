package giftshop.cart;

import giftshop.catalog.ProductShelf;
import giftshop.catalog.SellableProduct;
import giftshop.common.web.ConflictException;
import giftshop.common.web.InvalidFieldException;
import giftshop.common.web.NotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Guest bags: what shoppers collect before checkout. The bag module's entry point for checkout is
 * {@link #contents(String)} and {@link #markOrdered(UUID)}.
 */
@Service
@Transactional
public class Bags {

    /** Name of the HttpOnly cookie holding a guest's bag token; checkout reads it too. */
    public static final String COOKIE = "aachis_bag";
    /** Most of one product in a bag. */
    static final int MAX_QUANTITY = 20;
    /** Bags nobody touched for this long are removed. */
    static final Duration KEPT_FOR = Duration.ofDays(60);

    private static final Logger log = LoggerFactory.getLogger(Bags.class);

    /** A bag answer plus the cookie value to set, when a new bag was started. */
    record Changed(BagResponse bag, String newToken) {
    }

    private final BagRepository bags;
    private final ProductShelf shelf;

    Bags(BagRepository bags, ProductShelf shelf) {
        this.bags = bags;
        this.shelf = shelf;
    }

    /** The bag behind a cookie value, empty when there is none (or it was already ordered). */
    @Transactional(readOnly = true)
    public Optional<BagContents> contents(String token) {
        return activeBag(token).map(bag -> new BagContents(bag.getId(), bag.getLines().stream()
                .map(line -> new BagContents.Line(line.getOptionId(), line.getQuantity()))
                .toList()));
    }

    /** Closes the bag once its order is placed; runs in the order's transaction. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void markOrdered(UUID bagId) {
        bags.findById(bagId).ifPresent(Bag::markOrdered);
    }

    @Transactional(readOnly = true)
    BagResponse view(String token) {
        return activeBag(token).map(this::respond).orElseGet(BagResponse::empty);
    }

    Changed add(String token, String productSlug, int quantity) {
        SellableProduct product = shelf.findBySlug(productSlug == null ? "" : productSlug)
                .filter(SellableProduct::inTheShop)
                .orElseThrow(() -> new NotFoundException("This gift is not available right now."));
        String newToken = null;
        Bag bag = activeBag(token).orElse(null);
        if (bag == null) {
            newToken = BagTokens.newToken();
            bag = bags.save(Bag.forGuest(BagTokens.hash(newToken)));
        }
        int alreadyInBag = bag.lineFor(product.optionId()).map(BagLine::getQuantity).orElse(0);
        checkAvailable(product, alreadyInBag + quantity, alreadyInBag);
        bag.add(product.optionId(), quantity);
        bags.flush();
        return new Changed(respond(bag), newToken);
    }

    BagResponse changeQuantity(String token, UUID lineId, int quantity) {
        Bag bag = activeBag(token).orElseThrow(Bags::lineGone);
        BagLine line = bag.line(lineId).orElseThrow(Bags::lineGone);
        SellableProduct product = shelf.findByOptionIds(java.util.List.of(line.getOptionId())).get(line.getOptionId());
        if (product == null || !product.inTheShop()) {
            throw new ConflictException("This gift is no longer available. Please remove it from your bag.");
        }
        if (quantity > line.getQuantity()) {
            checkAvailable(product, quantity, 0);
        }
        line.setQuantity(quantity);
        bag.touch();
        bags.flush();
        return respond(bag);
    }

    BagResponse remove(String token, UUID lineId) {
        Bag bag = activeBag(token).orElseThrow(Bags::lineGone);
        bag.line(lineId).ifPresent(bag::remove);
        bags.flush();
        return respond(bag);
    }

    /** Daily: forgets bags that were left alone for {@link #KEPT_FOR}. */
    @Scheduled(cron = "0 30 3 * * *", zone = "Asia/Colombo")
    void removeOldBags() {
        int removed = bags.deleteUnusedSince(Instant.now().minus(KEPT_FOR));
        if (removed > 0) {
            log.info("Removed {} bags unused for {} days", removed, KEPT_FOR.toDays());
        }
    }

    private static void checkAvailable(SellableProduct product, int wanted, int alreadyInBag) {
        if (wanted > MAX_QUANTITY) {
            throw new InvalidFieldException("quantity", "You can order up to " + MAX_QUANTITY + " of one gift.");
        }
        if (product.stockOnHand() <= 0) {
            throw new ConflictException("Sorry, " + product.name() + " is sold out.");
        }
        if (wanted > product.stockOnHand()) {
            throw new ConflictException("Only " + product.stockOnHand() + " of " + product.name() + " left"
                    + (alreadyInBag > 0 ? ", and " + alreadyInBag + " are already in your bag." : "."));
        }
    }

    private Optional<Bag> activeBag(String token) {
        if (!BagTokens.looksValid(token)) {
            return Optional.empty();
        }
        return bags.findByGuestTokenHashAndStatus(BagTokens.hash(token), Bag.Status.ACTIVE);
    }

    private BagResponse respond(Bag bag) {
        return BagResponse.of(bag, shelf.findByOptionIds(bag.getLines().stream().map(BagLine::getOptionId).toList()));
    }

    private static NotFoundException lineGone() {
        return new NotFoundException("This item is no longer in your bag. Please reload the page.");
    }
}
