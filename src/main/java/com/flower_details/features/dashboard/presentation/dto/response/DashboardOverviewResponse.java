package com.flower_details.features.dashboard.presentation.dto.response;

import com.flower_details.features.dashboard.application.dto.view.DashboardOverviewView;
import com.flower_details.features.order.domain.model.FulfillmentType;
import com.flower_details.features.order.domain.model.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record DashboardOverviewResponse(
        long ordersInPeriod, BigDecimal salesInPeriod, long pendingOrders, long cancelledInPeriod,
        List<StatusCountResponse> ordersByStatus, List<RecentOrderResponse> recentOrders
) {
    public static DashboardOverviewResponse from(DashboardOverviewView view) {
        return new DashboardOverviewResponse(
                view.ordersInPeriod(), view.salesInPeriod(), view.pendingOrders(), view.cancelledInPeriod(),
                view.ordersByStatus().stream().map(StatusCountResponse::from).toList(),
                view.recentOrders().stream().map(RecentOrderResponse::from).toList()
        );
    }

    public record StatusCountResponse(OrderStatus status, long total) {
        static StatusCountResponse from(DashboardOverviewView.StatusCountView view) { return new StatusCountResponse(view.status(), view.total()); }
    }

    public record RecentOrderResponse(Long id, String orderNumber, String contactName, OrderStatus status, FulfillmentType fulfillmentType, BigDecimal total, Instant createdAt) {
        static RecentOrderResponse from(DashboardOverviewView.RecentOrderView view) {
            return new RecentOrderResponse(view.id(), view.orderNumber(), view.contactName(), view.status(), view.fulfillmentType(), view.total(), view.createdAt());
        }
    }
}
