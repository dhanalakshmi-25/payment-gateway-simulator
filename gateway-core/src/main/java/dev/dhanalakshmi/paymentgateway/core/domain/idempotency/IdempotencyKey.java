package dev.dhanalakshmi.paymentgateway.core.domain.idempotency;

import java.time.Instant;
import java.util.UUID;

public record IdempotencyKey(
        String key,
        String requestHash,
        UUID paymentId,
        Instant createdAt) {

    public static IdempotencyKey create(String key, String requestHash, UUID paymentId) {
        return new IdempotencyKey(key, requestHash, paymentId, Instant.now());
    }
}
