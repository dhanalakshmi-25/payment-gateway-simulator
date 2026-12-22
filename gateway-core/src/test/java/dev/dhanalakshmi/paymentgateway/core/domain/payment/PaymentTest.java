package dev.dhanalakshmi.paymentgateway.core.domain.payment;

import dev.dhanalakshmi.paymentgateway.core.domain.common.Money;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentTest {

    @Test
    void capturingSetsAcquirerReference() {
        Payment payment = Payment.create(UUID.randomUUID(), UUID.randomUUID(), Money.of(new BigDecimal("250.00"), "INR"), "tok_123");

        payment.markCaptured("ACQ-REF-1");

        assertThat(payment.status()).isEqualTo(PaymentStatus.CAPTURED);
        assertThat(payment.acquirerReference()).isEqualTo("ACQ-REF-1");
    }

    @Test
    void cannotCaptureTwice() {
        Payment payment = Payment.create(UUID.randomUUID(), UUID.randomUUID(), Money.of(new BigDecimal("250.00"), "INR"), "tok_123");

        payment.markCaptured("ACQ-REF-1");

        assertThatThrownBy(() -> payment.markCaptured("ACQ-REF-2")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void declinedPaymentRecordsReason() {
        Payment payment = Payment.create(UUID.randomUUID(), UUID.randomUUID(), Money.of(new BigDecimal("250.00"), "INR"), "tok_123");

        payment.markDeclined("insufficient_funds");

        assertThat(payment.status()).isEqualTo(PaymentStatus.DECLINED);
        assertThat(payment.failureReason()).isEqualTo("insufficient_funds");
    }
}
