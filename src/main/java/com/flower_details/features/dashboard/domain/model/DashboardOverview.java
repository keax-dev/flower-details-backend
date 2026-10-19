package com.flower_details.features.dashboard.domain.model;

import java.math.BigDecimal;
import java.util.List;

public record DashboardOverview(
        long ordersInPeriod,
        BigDecimal salesInPeriod,
        long pendingOrders,
        long cancelledInPeriod,
        List<DashboardStatusCount> ordersByStatus,
        List<DashboardRecentOrder> recentOrders
) {
}
