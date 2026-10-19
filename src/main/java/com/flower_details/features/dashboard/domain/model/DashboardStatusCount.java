package com.flower_details.features.dashboard.domain.model;

import com.flower_details.features.order.domain.model.OrderStatus;

public record DashboardStatusCount(OrderStatus status, long total) {
}
