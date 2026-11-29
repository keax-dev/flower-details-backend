package com.flower_details.features.order.domain.model;

import com.flower_details.shared.domain.DomainException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    @Test
    void createsAndNormalizesAValidPickupOrder() {
        var order = pickupOrder();

        assertThat(order.status()).isEqualTo(OrderStatus.GENERATED);
        assertThat(order.fulfillmentType()).isEqualTo(FulfillmentType.PICKUP);
        assertThat(order.contactName()).isEqualTo("Ana Perez");
        assertThat(order.additionalInstructions()).isNull();
    }

    @Test
    void rejectsRequiredFieldsAndInvalidTotals() {
        assertThatThrownBy(() -> Order.create(" ", 1L, FulfillmentType.PICKUP, BigDecimal.ONE, "Ana", "099", null, null)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> Order.create("FD-1", null, FulfillmentType.PICKUP, BigDecimal.ONE, "Ana", "099", null, null)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> Order.create("FD-1", 1L, FulfillmentType.PICKUP, BigDecimal.ZERO, "Ana", "099", null, null)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> Order.create("FD-1", 1L, FulfillmentType.PICKUP, BigDecimal.ONE, "", "099", null, null)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> Order.create("FD-1", 1L, FulfillmentType.PICKUP, BigDecimal.ONE, "Ana", "", null, null)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> Order.create("FD-1", 1L, FulfillmentType.DELIVERY, BigDecimal.ONE, "Ana", "099", null, null)).isInstanceOf(DomainException.class);
    }

    @Test
    void assignsOnlyGeneratedOrAssignedOrdersAndKeepsInitialAssignmentTime() {
        var order = pickupOrder();

        assertThatThrownBy(() -> order.assignTo(null, NOW)).isInstanceOf(DomainException.class);
        order.assignTo(4L, NOW);
        order.assignTo(5L, NOW.plusSeconds(60));

        assertThat(order.status()).isEqualTo(OrderStatus.ASSIGNED);
        assertThat(order.assignedOperatorId()).isEqualTo(5L);
        assertThat(order.assignedAt()).isEqualTo(NOW);

        order.changeStatus(OrderStatus.IN_PREPARATION, NOW);
        assertThatThrownBy(() -> order.assignTo(6L, NOW)).isInstanceOf(DomainException.class);
    }

    @Test
    void advancesPickupOrdersThroughTheirAllowedWorkflow() {
        var order = assignedPickupOrder();

        order.changeStatus(OrderStatus.IN_PREPARATION, NOW);
        order.changeStatus(OrderStatus.READY_FOR_DELIVERY, NOW.plusSeconds(1));
        order.changeStatus(OrderStatus.DELIVERED, NOW.plusSeconds(2));

        assertThat(order.status()).isEqualTo(OrderStatus.DELIVERED);
        assertThat(order.preparationStartedAt()).isEqualTo(NOW);
        assertThat(order.readyAt()).isEqualTo(NOW.plusSeconds(1));
        assertThat(order.deliveredAt()).isEqualTo(NOW.plusSeconds(2));
    }

    @Test
    void advancesDeliveryOrdersAndRejectsInvalidManualTransitions() {
        var order = deliveryOrder();
        order.assignTo(4L, NOW);

        assertThatThrownBy(() -> order.changeStatus(OrderStatus.ON_THE_WAY, NOW)).isInstanceOf(DomainException.class);
        order.changeStatus(OrderStatus.IN_PREPARATION, NOW);
        order.changeStatus(OrderStatus.READY_FOR_DELIVERY, NOW.plusSeconds(1));
        order.changeStatus(OrderStatus.ON_THE_WAY, NOW.plusSeconds(2));
        order.changeStatus(OrderStatus.DELIVERED, NOW.plusSeconds(3));

        assertThat(order.dispatchedAt()).isEqualTo(NOW.plusSeconds(2));
        assertThatThrownBy(() -> order.changeStatus(OrderStatus.GENERATED, NOW)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> pickupOrder().changeStatus(OrderStatus.IN_PREPARATION, NOW)).isInstanceOf(DomainException.class);
    }

    @Test
    void cancelsOnlyNonTerminalOrdersWithAReason() {
        var order = pickupOrder();
        assertThatThrownBy(() -> order.cancel(" ", NOW)).isInstanceOf(DomainException.class);

        order.cancel(" Cliente no puede retirar ", NOW);
        assertThat(order.status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order.cancellationReason()).isEqualTo("Cliente no puede retirar");
        assertThat(order.cancelledAt()).isEqualTo(NOW);
        assertThatThrownBy(() -> order.cancel("Otra razon", NOW)).isInstanceOf(DomainException.class);
    }

    private static Order pickupOrder() {
        return Order.create("FD-1", 1L, FulfillmentType.PICKUP, new BigDecimal("15.50"), " Ana Perez ", "0999999999", null, " ");
    }

    private static Order assignedPickupOrder() {
        var order = pickupOrder();
        order.assignTo(4L, NOW);
        return order;
    }

    private static Order deliveryOrder() {
        return Order.create("FD-2", 1L, FulfillmentType.DELIVERY, new BigDecimal("15.50"), "Ana Perez", "0999999999", "Calle 1", null);
    }
}
