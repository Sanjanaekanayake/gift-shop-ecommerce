package giftshop.catalog.product;

import giftshop.common.web.ConflictException;
import giftshop.common.web.InvalidFieldException;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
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
        writeStock(optionId, after);
        return movements.save(new StockMovement(optionId, type, change, after, reason, actorId));
    }

    /**
     * Takes stock for an order line. Locks the option's row, then takes the stock only while the
     * product is in the shop and enough is left; the database check (stock_on_hand >= 0) is the last guard.
     *
     * @return empty when taken; otherwise how many could have been sold (0 when not in the shop)
     */
    @Transactional(propagation = Propagation.MANDATORY)
    Optional<Integer> takeForOrder(UUID optionId, int quantity, UUID orderId, UUID orderLineId) {
        Object[] row = (Object[]) entityManager.createNativeQuery("""
                        select v.stock_on_hand, p.status, v.active from product_variants v
                        join products p on p.id = v.product_id
                        where v.id = :id for update of v
                        """)
                .setParameter("id", optionId)
                .getResultStream().findFirst().orElse(null);
        if (row == null) {
            return Optional.of(0);
        }
        int current = ((Number) row[0]).intValue();
        boolean sellable = ProductStatus.ACTIVE.name().equals(row[1]) && Boolean.TRUE.equals(row[2]);
        if (!sellable) {
            return Optional.of(0);
        }
        if (current < quantity) {
            return Optional.of(current);
        }
        int after = current - quantity;
        writeStock(optionId, after);
        movements.save(StockMovement.forOrder(optionId, StockMovementType.SALE, -quantity, after, null, null, orderId,
                orderLineId));
        return Optional.empty();
    }

    /** Puts back the stock of a cancelled order line, once: a repeated call finds the earlier return and does nothing. */
    @Transactional(propagation = Propagation.MANDATORY)
    void returnFromCancelledOrder(UUID optionId, int quantity, UUID orderId, UUID orderLineId, UUID actorId) {
        int current = lockAndReadStock(optionId);
        if (movements.existsByOrderLineIdAndType(orderLineId, StockMovementType.CANCEL_RETURN)
                || !movements.existsByOrderLineIdAndType(orderLineId, StockMovementType.SALE)) {
            return;
        }
        int after = current + quantity;
        writeStock(optionId, after);
        movements.save(StockMovement.forOrder(optionId, StockMovementType.CANCEL_RETURN, quantity, after,
                "Order cancelled", actorId, orderId, orderLineId));
    }

    private void writeStock(UUID optionId, int stock) {
        entityManager.createNativeQuery("update product_variants set stock_on_hand = :stock, updated_at = now() where id = :id")
                .setParameter("stock", stock)
                .setParameter("id", optionId)
                .executeUpdate();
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
