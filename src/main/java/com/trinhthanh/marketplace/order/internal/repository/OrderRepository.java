package com.trinhthanh.marketplace.order.internal.repository;

import com.trinhthanh.marketplace.order.internal.entity.Order;
import com.trinhthanh.marketplace.order.internal.entity.enums.CancelReason;
import com.trinhthanh.marketplace.order.internal.entity.enums.CancelledBy;
import com.trinhthanh.marketplace.order.internal.entity.enums.OrderStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Orders with their items. Every Buyer read is scoped to the caller's User ID, so another Buyer's Order is never reachable. */
public interface OrderRepository extends JpaRepository<Order, UUID> {

    /** Whether the Checkout has an Order that is not cancelled. */
    boolean existsByCheckoutIdAndStatusNot(UUID checkoutId, OrderStatus status);

    /** The Buyer's Order with its items, in one query. */
    @EntityGraph(attributePaths = "items")
    Optional<Order> findByIdAndBuyerId(UUID id, UUID buyerId);

    /** The first page of the Buyer's Orders in these statuses, newest first. */
    @Query("""
            select new com.trinhthanh.marketplace.order.internal.repository.OrderSummaryRow(
                o.id, o.shopId, o.status, o.placedAt, o.payableTotal)
            from Order o
            where o.buyerId = :buyerId and o.status in :statuses
            order by o.placedAt desc, o.id desc
            """)
    List<OrderSummaryRow> buyerFirstPage(
            @Param("buyerId") UUID buyerId, @Param("statuses") Collection<OrderStatus> statuses, Limit limit);

    /** As {@link #buyerFirstPage}, for the rows after the cursor {@code (placedAt, id)}. */
    @Query("""
            select new com.trinhthanh.marketplace.order.internal.repository.OrderSummaryRow(
                o.id, o.shopId, o.status, o.placedAt, o.payableTotal)
            from Order o
            where o.buyerId = :buyerId and o.status in :statuses
              and (o.placedAt < :at or (o.placedAt = :at and o.id < :id))
            order by o.placedAt desc, o.id desc
            """)
    List<OrderSummaryRow> buyerPageAfter(
            @Param("buyerId") UUID buyerId,
            @Param("statuses") Collection<OrderStatus> statuses,
            @Param("at") Instant at,
            @Param("id") UUID id,
            Limit limit);

    /** The items of these Orders, in one query. */
    @Query("""
            select new com.trinhthanh.marketplace.order.internal.repository.OrderItemRow(
                i.order.id, i.productName, i.optionValues, i.imageId, i.quantity)
            from OrderItem i
            where i.order.id in :orderIds
            order by i.id
            """)
    List<OrderItemRow> itemsOf(@Param("orderIds") Collection<UUID> orderIds);

    /** How many of the Buyer's Orders have each status, in one grouped query. A status with none is absent. */
    @Query("""
            select new com.trinhthanh.marketplace.order.internal.repository.StatusCountRow(o.status, count(o))
            from Order o
            where o.buyerId = :buyerId
            group by o.status
            """)
    List<StatusCountRow> buyerCounts(@Param("buyerId") UUID buyerId);

    /** The Shop's Order with its items, in one query. */
    @EntityGraph(attributePaths = "items")
    Optional<Order> findByIdAndShopId(UUID id, UUID shopId);

    /** A page of the Shop's Orders in these statuses, newest first. */
    @Query(value = """
                    select new com.trinhthanh.marketplace.order.internal.repository.OrderSummaryRow(
                        o.id, o.shopId, o.status, o.placedAt, o.payableTotal)
                    from Order o
                    where o.shopId = :shopId and o.status in :statuses
                    order by o.placedAt desc, o.id desc
                    """, countQuery = "select count(o) from Order o where o.shopId = :shopId and o.status in :statuses")
    Page<OrderSummaryRow> shopPage(
            @Param("shopId") UUID shopId, @Param("statuses") Collection<OrderStatus> statuses, Pageable pageable);

    /** The Order with its items, in one query. */
    @EntityGraph(attributePaths = "items")
    Optional<Order> findWithItemsById(UUID id);

    /** A page of every Order, newest first, narrowed by each filter that is not null. */
    @Query(value = """
                    select new com.trinhthanh.marketplace.order.internal.repository.OrderSummaryRow(
                        o.id, o.shopId, o.status, o.placedAt, o.payableTotal)
                    from Order o
                    where (:status is null or o.status = :status)
                      and (:shopId is null or o.shopId = :shopId)
                      and (:buyerId is null or o.buyerId = :buyerId)
                    order by o.placedAt desc, o.id desc
                    """, countQuery = """
                    select count(o) from Order o
                    where (:status is null or o.status = :status)
                      and (:shopId is null or o.shopId = :shopId)
                      and (:buyerId is null or o.buyerId = :buyerId)
                    """)
    Page<OrderSummaryRow> adminPage(
            @Param("status") @Nullable OrderStatus status,
            @Param("shopId") @Nullable UUID shopId,
            @Param("buyerId") @Nullable UUID buyerId,
            Pageable pageable);

    /** How many of the Shop's Orders have each status, in one grouped query. A status with none is absent. */
    @Query("""
            select new com.trinhthanh.marketplace.order.internal.repository.StatusCountRow(o.status, count(o))
            from Order o
            where o.shopId = :shopId
            group by o.status
            """)
    List<StatusCountRow> shopCounts(@Param("shopId") UUID shopId);

    /**
     * Moves the Shop's Order from {@code from} to CONFIRMED (concurrency.md#conditional-updates). Zero rows means it
     * is unknown, another Shop's or no longer in {@code from}.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Order o set o.status = :to, o.confirmedAt = :now, o.version = o.version + 1,
                o.updatedAt = :now, o.updatedBy = :actor
            where o.id = :id and o.shopId = :shopId and o.status = :from
            """)
    int confirm(
            @Param("id") UUID id,
            @Param("shopId") UUID shopId,
            @Param("from") OrderStatus from,
            @Param("to") OrderStatus to,
            @Param("now") Instant now,
            @Param("actor") UUID actor);

    /** As {@link #confirm}, for Shipping: it also stores the carrier and tracking number. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Order o set o.status = :to, o.shippedAt = :now, o.carrierName = :carrier,
                o.trackingNumber = :tracking, o.version = o.version + 1, o.updatedAt = :now, o.updatedBy = :actor
            where o.id = :id and o.shopId = :shopId and o.status = :from
            """)
    int ship(
            @Param("id") UUID id,
            @Param("shopId") UUID shopId,
            @Param("from") OrderStatus from,
            @Param("to") OrderStatus to,
            @Param("carrier") @Nullable String carrier,
            @Param("tracking") @Nullable String tracking,
            @Param("now") Instant now,
            @Param("actor") UUID actor);

    /**
     * Cancels the Shop's Order if it is in one of {@code from}. Zero rows means it is unknown, another Shop's or past
     * cancelling.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Order o set o.status = :to, o.cancelledAt = :now, o.cancelledBy = :by, o.cancelReason = :reason,
                o.cancelNote = :note, o.version = o.version + 1, o.updatedAt = :now, o.updatedBy = :actor
            where o.id = :id and o.shopId = :shopId and o.status in :from
            """)
    int cancelByShop(
            @Param("id") UUID id,
            @Param("shopId") UUID shopId,
            @Param("from") Collection<OrderStatus> from,
            @Param("to") OrderStatus to,
            @Param("by") CancelledBy by,
            @Param("reason") CancelReason reason,
            @Param("note") @Nullable String note,
            @Param("now") Instant now,
            @Param("actor") UUID actor);

    /** As {@link #cancelByShop}, for the Buyer's own Order. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Order o set o.status = :to, o.cancelledAt = :now, o.cancelledBy = :by, o.cancelReason = :reason,
                o.cancelNote = :note, o.version = o.version + 1, o.updatedAt = :now, o.updatedBy = :actor
            where o.id = :id and o.buyerId = :actor and o.status in :from
            """)
    int cancelByBuyer(
            @Param("id") UUID id,
            @Param("from") Collection<OrderStatus> from,
            @Param("to") OrderStatus to,
            @Param("by") CancelledBy by,
            @Param("reason") @Nullable CancelReason reason,
            @Param("note") @Nullable String note,
            @Param("now") Instant now,
            @Param("actor") UUID actor);

    /**
     * Moves the Buyer's Order from {@code from} to COMPLETED. Zero rows means it is unknown, another Buyer's or no
     * longer in {@code from}.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Order o set o.status = :to, o.completedAt = :now, o.version = o.version + 1,
                o.updatedAt = :now, o.updatedBy = :actor
            where o.id = :id and o.buyerId = :actor and o.status = :from
            """)
    int complete(
            @Param("id") UUID id,
            @Param("from") OrderStatus from,
            @Param("to") OrderStatus to,
            @Param("now") Instant now,
            @Param("actor") UUID actor);

    /** The IDs of up to {@code limit} Orders in {@code status} shipped at or before {@code cutoff}, oldest first. */
    @Query("""
            select o.id from Order o where o.status = :status and o.shippedAt <= :cutoff
            order by o.shippedAt, o.id
            """)
    List<UUID> findIdsShippedUpTo(@Param("status") OrderStatus status, @Param("cutoff") Instant cutoff, Limit limit);

    /** Moves the Order from {@code from} to COMPLETED for the platform. Zero rows means it is no longer in {@code from}. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update Order o set o.status = :to, o.completedAt = :now, o.version = o.version + 1, o.updatedAt = :now
            where o.id = :id and o.status = :from
            """)
    int autoComplete(
            @Param("id") UUID id,
            @Param("from") OrderStatus from,
            @Param("to") OrderStatus to,
            @Param("now") Instant now);
}
