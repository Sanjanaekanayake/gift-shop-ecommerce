package giftshop.catalog.product;

import giftshop.common.web.ConflictException;
import giftshop.common.web.InvalidFieldException;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * The only place that changes a stock count. Each change locks the option's row, checks that stock
 * stays at zero or above, writes the new count and adds a ledger line, all in one transaction, so two
 * changes at the same moment cannot lose each other.
 */
@Component
class StockLedger {

    private final EntityManager entityManager;
    private final StockMovementRepository movements;

    StockLedger(EntityManager entityManager, StockMovementRepository movements) {
        this.entityManager = entityManager;
        this.movements = movements;
    }

    /** Records the opening stock of a product that was just created with it. */
    @Transactional(propagation = Propagation.MANDATORY)
    void recordOpeningStock(UUID optionId, int openingStock, UUID actorId) {
        if (openingStock > 0) {
            movements.save(new StockMovement(optionId, StockMovementType.RESTOCK, openingStock, openingStock,
                    "Opening stock", actorId));
        }
    }

    /**
     * Applies an admin's stock change.
     *
     * @param amount for ADJUSTMENT the counted stock (the new total); otherwise how many items arrived or were removed
     */
    @Transactional(propagation = Propagation.MANDATORY)
    StockMovement recordByAdmin(UUID optionId, StockMovementType type, int amount, String reason, UUID actorId) {
        int current = lockAndReadStock(optionId);
        int change = switch (type) {
            case RESTOCK -> amount;
            case DAMAGED, EXPIRED -> -amount;
            case ADJUSTMENT -> amount - current;
            case SALE, CANCEL_RETURN -> throw new IllegalArgumentException(type + " is recorded by orders");
        };
        if (change == 0) {
            throw new InvalidFieldException("quantity", "The stock is already " + current + ".");
        }
        int after = current + change;
        if (after < 0) {
            throw new ConflictException("Only " + current + " in stock, so " + amount + " cannot be removed.");
        }
        entityManager.createNativeQuery("update product_variants set stock_on_hand = :stock, updated_at = now() where id = :id")
                .setParameter("stock", after)
                .setParameter("id", optionId)
                .executeUpdate();
        return movements.save(new StockMovement(optionId, type, change, after, reason, actorId));
    }

    /** The current count, read with a row lock that is held until the transaction ends. */
    int lockAndReadStock(UUID optionId) {
        Number stock = (Number) entityManager
                .createNativeQuery("select stock_on_hand from product_variants where id = :id for update")
                .setParameter("id", optionId)
                .getSingleResult();
        return stock.intValue();
    }
}
