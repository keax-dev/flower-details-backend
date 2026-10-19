package com.flower_details.features.dashboard.application.dto.view;

import com.flower_details.features.dashboard.domain.model.DashboardOverview;
import com.flower_details.features.dashboard.domain.model.DashboardRecentOrder;
import com.flower_details.features.dashboard.domain.model.DashboardStatusCount;
import com.flower_details.features.order.domain.model.FulfillmentType;
import com.flower_details.features.order.domain.model.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record DashboardOverviewView(
        long ordersInPeriod,
        BigDecimal salesInPeriod,
        long pendingOrders,
        long cancelledInPeriod,
        List<StatusCountView> ordersByStatus,
        List<RecentOrderView> recentOrders
) {
    public static DashboardOverviewView from(DashboardOverview overview) {
        return new DashboardOverviewView(
                overview.ordersInPeriod(), overview.salesInPeriod(), overview.pendingOrders(), overview.cancelledInPeriod(),
                overview.ordersByStatus().stream().map(StatusCountView::from).toList(),
                overview.recentOrders().stream().map(RecentOrderView::from).toList()
        );
    }

    public record StatusCountView(OrderStatus status, long total) {
        static StatusCountView from(DashboardStatusCount statusCount) {
            return new StatusCountView(statusCount.status(), statusCount.total());
        }
    }

    public record RecentOrderView(
            Long id, String orderNumber, String contactName, OrderStatus status, FulfillmentType fulfillmentType, BigDecimal total, Instant createdAt
    ) {
        static RecentOrderView from(DashboardRecentOrder order) {
            return new RecentOrderView(
                    order.id(), order.orderNumber(), order.contactName(), order.status(), order.fulfillmentType(), order.total(), order.createdAt()
            );
        }
    }
}
