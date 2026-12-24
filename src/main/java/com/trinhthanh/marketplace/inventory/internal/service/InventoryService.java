package com.trinhthanh.marketplace.inventory.internal.service;

import com.trinhthanh.marketplace.inventory.api.InventoryApi;
import com.trinhthanh.marketplace.inventory.api.ReservationLine;
import com.trinhthanh.marketplace.inventory.event.StockChangedEvent;
import com.trinhthanh.marketplace.inventory.exception.InventoryErrorCode;
import com.trinhthanh.marketplace.inventory.internal.entity.Reservation;
import com.trinhthanh.marketplace.inventory.internal.entity.enums.ReservationStatus;
import com.trinhthanh.marketplace.inventory.internal.repository.ReservationRepository;
import com.trinhthanh.marketplace.inventory.internal.repository.StockRepository;
import com.trinhthanh.marketplace.shared.error.DomainException;
import java.time.Clock;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Stock writes run in the caller's transaction, so a refusal rolls the caller's changes back too. */
@Service
class InventoryService implements InventoryApi {

    private final StockRepository stocks;
    private final ReservationRepository reservations;
    private final Clock clock;
    private final ApplicationEventPublisher publisher;

    InventoryService(
            StockRepository stocks,
            ReservationRepository reservations,
            Clock clock,
            ApplicationEventPublisher publisher) {
        this.stocks = stocks;
        this.reservations = reservations;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void create(UUID variantId, int onHand) {
        stocks.insert(variantId, onHand, clock.instant());
        publisher.publishEvent(new StockChangedEvent(variantId, 0, onHand));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void setOnHand(UUID variantId, int onHand) {
        if (stocks.setOnHand(variantId, onHand, clock.instant()) == 0) {
            throw new DomainException(InventoryErrorCode.INVENTORY_ON_HAND_BELOW_RESERVED);
        }
        publishSnapshot(variantId);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void reserve(List<ReservationLine> lines) {
        List<ReservationLine> ordered = lines.stream()
                .sorted(Comparator.comparing(ReservationLine::variantId))
                .toList();
        for (ReservationLine line : ordered) {
            if (stocks.reserve(line.variantId(), line.quantity(), clock.instant()) == 0) {
                throw new DomainException(InventoryErrorCode.INVENTORY_INSUFFICIENT_STOCK);
            }
            publishSnapshot(line.variantId());
        }
        reservations.saveAll(ordered.stream()
                .map(line -> Reservation.active(line.orderId(), line.variantId(), line.quantity()))
                .toList());
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void commit(UUID orderId) {
        // The status flip is the guard: a repeat, or a racing commit, finds no ACTIVE row to flip and changes nothing.
        for (Reservation held :
                reservations.findByOrderIdAndStatusOrderByVariantId(orderId, ReservationStatus.ACTIVE)) {
            if (reservations.commit(held.getId(), clock.instant()) == 0) {
                continue;
            }
            if (stocks.commit(held.getVariantId(), held.getQuantity(), clock.instant()) == 0) {
                throw new IllegalStateException("Reservation " + held.getId() + " is not held by its Stock");
            }
            publishSnapshot(held.getVariantId());
        }
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void release(UUID orderId) {
        for (Reservation held :
                reservations.findByOrderIdAndStatusOrderByVariantId(orderId, ReservationStatus.ACTIVE)) {
            if (reservations.release(held.getId(), clock.instant()) == 0) {
                continue;
            }
            if (stocks.release(held.getVariantId(), held.getQuantity(), clock.instant()) == 0) {
                throw new IllegalStateException("Reservation " + held.getId() + " is not held by its Stock");
            }
            publishSnapshot(held.getVariantId());
        }
    }

    /** The write holds the row's lock until commit, so this read sees exactly what it wrote. */
    private void publishSnapshot(UUID variantId) {
        Object[] row = stocks.snapshot(variantId).getFirst();
        publisher.publishEvent(
                new StockChangedEvent(variantId, ((Number) row[1]).longValue(), ((Number) row[0]).intValue()));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, Integer> onHand(Collection<UUID> variantIds) {
        Map<UUID, Integer> onHand = new HashMap<>();
        if (!variantIds.isEmpty()) {
            for (Object[] row : stocks.onHand(variantIds)) {
                onHand.put((UUID) row[0], ((Number) row[1]).intValue());
            }
        }
        return onHand;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, Integer> available(Collection<UUID> variantIds) {
        Map<UUID, Integer> available = new HashMap<>();
        if (!variantIds.isEmpty()) {
            for (Object[] row : stocks.available(variantIds)) {
                available.put((UUID) row[0], ((Number) row[1]).intValue());
            }
        }
        return available;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void delete(UUID variantId) {
        stocks.deleteByVariantId(variantId);
    }
}
