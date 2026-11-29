package com.flower_details.features.product.domain.model;

import com.flower_details.shared.domain.DomainException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductTest {

    @Test
    void createsUpdatesAndDeactivatesAProduct() {
        var product = Product.create(1L, " Rosas ", " Ramo rojo ", new BigDecimal("12.50"), true);

        product.update(2L, " Lirios ", " Arreglo blanco ", new BigDecimal("18.00"), true);
        product.deactivate();

        assertThat(product.categoryId()).isEqualTo(2L);
        assertThat(product.title()).isEqualTo("Lirios");
        assertThat(product.description()).isEqualTo("Arreglo blanco");
        assertThat(product.active()).isFalse();
    }

    @Test
    void rejectsMissingFieldsNonPositivePricesAndTextThatExceedsLimits() {
        assertThatThrownBy(() -> Product.create(null, "Rosas", "Ramo", BigDecimal.ONE, true)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> Product.create(1L, "", "Ramo", BigDecimal.ONE, true)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> Product.create(1L, "Rosas", "", BigDecimal.ONE, true)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> Product.create(1L, "Rosas", "Ramo", null, true)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> Product.create(1L, "Rosas", "Ramo", BigDecimal.ZERO, true)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> Product.create(1L, "x".repeat(161), "Ramo", BigDecimal.ONE, true)).isInstanceOf(DomainException.class);
    }
}
