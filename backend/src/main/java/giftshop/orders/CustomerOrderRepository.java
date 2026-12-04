package giftshop.orders;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

interface CustomerOrderRepository extends JpaRepository<CustomerOrder, UUID>, JpaSpecificationExecutor<CustomerOrder> {

    Optional<CustomerOrder> findByIdempotencyKey(String idempotencyKey);

    Optional<CustomerOrder> findByOrderNumber(String orderNumber);

    long countByStatus(OrderStatus status);

    @Query("""
            select count(o) from CustomerOrder o
            where o.deliveryDate = :date and o.status not in (giftshop.orders.OrderStatus.CANCELLED)
              and o.parcel.status <> giftshop.orders.DeliveryStatus.DELIVERED
            """)
    long countStillToDeliverOn(LocalDate date);

    @Query("select count(o) from CustomerOrder o where o.parcel.status = giftshop.orders.DeliveryStatus.OUT_FOR_DELIVERY")
    long countOutForDelivery();

    @Query("""
            select count(o) from CustomerOrder o
            where o.status = giftshop.orders.OrderStatus.PACKED
              and o.parcel.status in (giftshop.orders.DeliveryStatus.NOT_ARRANGED, giftshop.orders.DeliveryStatus.ARRANGED)
            """)
    long countPackedWaitingForRider();

    @Query("""
            select count(o) from CustomerOrder o
            where o.payment.status in (giftshop.orders.PaymentStatus.COLLECTED, giftshop.orders.PaymentStatus.DISPUTED)
            """)
    long countCashToFollowUp();
}
