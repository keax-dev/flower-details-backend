package com.flower_details.features.dashboard.domain.model;

import com.flower_details.features.order.domain.model.FulfillmentType;
import com.flower_details.features.order.domain.model.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record DashboardRecentOrder(
        Long id,
        String orderNumber,
        String contactName,
        OrderStatus status,
        FulfillmentType fulfillmentType,
        BigDecimal total,
        Instant createdAt
) {
}
