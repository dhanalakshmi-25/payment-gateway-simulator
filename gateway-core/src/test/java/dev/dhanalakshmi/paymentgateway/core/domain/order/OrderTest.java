package dev.dhanalakshmi.paymentgateway.core.domain.order;

import dev.dhanalakshmi.paymentgateway.core.domain.common.Money;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderTest {

    @Test
    void createsInCreatedStatus() {
        Order order = Order.create(UUID.randomUUID(), Money.of(new BigDecimal("500.00"), "INR"), "receipt-1");

        assertThat(order.status()).isEqualTo(OrderStatus.CREATED);
    }

    @Test
    void rejectsNonPositiveAmount() {
        assertThatThrownBy(() -> Order.create(UUID.randomUUID(), Money.zero("INR"), "receipt-1"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void cannotBePaidTwice() {
        Order order = Order.create(UUID.randomUUID(), Money.of(new BigDecimal("500.00"), "INR"), "receipt-1");

        order.markPaid();

        assertThatThrownBy(order::markPaid).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void cannotBeCancelledOnceAttempted() {
        Order order = Order.create(UUID.randomUUID(), Money.of(new BigDecimal("500.00"), "INR"), "receipt-1");

        order.markAttempted();

        assertThatThrownBy(order::markCancelled).isInstanceOf(IllegalStateException.class);
    }
}
