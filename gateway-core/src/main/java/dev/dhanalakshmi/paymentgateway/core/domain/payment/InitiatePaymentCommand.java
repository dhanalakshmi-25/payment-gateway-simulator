package dev.dhanalakshmi.paymentgateway.core.domain.payment;

import java.util.UUID;

public record InitiatePaymentCommand(
        UUID orderId,
        String cardToken,
        String idempotencyKey,
        String requestHash) {
}
