package com.flower_details.features.dashboard.infrastructure.persistence.repository;

import com.flower_details.features.dashboard.domain.model.DashboardOverview;
import com.flower_details.features.dashboard.domain.model.DashboardRecentOrder;
import com.flower_details.features.dashboard.domain.model.DashboardStatusCount;
import com.flower_details.features.dashboard.domain.repository.DashboardRepository;
import com.flower_details.features.order.domain.model.OrderStatus;
import com.flower_details.features.order.infrastructure.persistence.entity.OrderJpaEntity;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;

@Repository
@RequiredArgsConstructor
class JpaDashboardRepository implements DashboardRepository {

    private static final Set<OrderStatus> PENDING_STATUSES = Set.of(
            OrderStatus.GENERATED, OrderStatus.ASSIGNED, OrderStatus.IN_PREPARATION, OrderStatus.READY_FOR_DELIVERY, OrderStatus.ON_THE_WAY
    );

    private final EntityManager entityManager;

    @Override
    public DashboardOverview overview(Instant dayStart, Instant nextDayStart) {
        long ordersToday = count("select count(order) from OrderJpaEntity order where order.createdAt >= :dayStart and order.createdAt < :nextDayStart", dayStart, nextDayStart);
        long pendingOrders = entityManager.createQuery(
                        "select count(order) from OrderJpaEntity order where order.status in :statuses and order.createdAt >= :dayStart and order.createdAt < :nextDayStart",
                        Long.class
                )
                .setParameter("statuses", PENDING_STATUSES)
                .setParameter("dayStart", dayStart)
                .setParameter("nextDayStart", nextDayStart)
                .getSingleResult();
        long cancelledToday = count("select count(order) from OrderJpaEntity order where order.cancelledAt >= :dayStart and order.cancelledAt < :nextDayStart", dayStart, nextDayStart);
        BigDecimal salesToday = entityManager.createQuery(
                        "select coalesce(sum(order.total), 0) from OrderJpaEntity order where order.status = :status and order.deliveredAt >= :dayStart and order.deliveredAt < :nextDayStart",
                        BigDecimal.class
                )
                .setParameter("status", OrderStatus.DELIVERED)
                .setParameter("dayStart", dayStart)
                .setParameter("nextDayStart", nextDayStart)
                .getSingleResult();

        List<DashboardStatusCount> ordersByStatus = entityManager.createQuery(
                        "select order.status, count(order) from OrderJpaEntity order where order.createdAt >= :dayStart and order.createdAt < :nextDayStart group by order.status",
                        Object[].class
                )
                .setParameter("dayStart", dayStart)
                .setParameter("nextDayStart", nextDayStart)
                .getResultList().stream()
                .map(result -> new DashboardStatusCount((OrderStatus) result[0], (Long) result[1]))
                .toList();
        List<DashboardRecentOrder> recentOrders = entityManager.createQuery(
                        "select order from OrderJpaEntity order where order.createdAt >= :dayStart and order.createdAt < :nextDayStart order by order.createdAt desc",
                        OrderJpaEntity.class
                )
                .setParameter("dayStart", dayStart)
                .setParameter("nextDayStart", nextDayStart)
                .setMaxResults(5)
                .getResultList().stream()
                .map(order -> new DashboardRecentOrder(
                        order.getId(), order.getOrderNumber(), order.getContactName(), order.getStatus(), order.getFulfillmentType(), order.getTotal(), order.getCreatedAt()
                ))
                .toList();
        return new DashboardOverview(ordersToday, salesToday == null ? BigDecimal.ZERO : salesToday, pendingOrders, cancelledToday, ordersByStatus, recentOrders);
    }

    private long count(String jpql, Instant dayStart, Instant nextDayStart) {
        return entityManager.createQuery(jpql, Long.class)
                .setParameter("dayStart", dayStart)
                .setParameter("nextDayStart", nextDayStart)
                .getSingleResult();
    }
}
