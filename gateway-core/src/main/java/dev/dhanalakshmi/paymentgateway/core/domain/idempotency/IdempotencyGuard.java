package dev.dhanalakshmi.paymentgateway.core.domain.idempotency;

import java.util.UUID;

public class IdempotencyGuard {

    public enum Outcome {
        PROCEED,
        REPLAY
    }

    public record Decision(Outcome outcome, UUID existingPaymentId) {
    }

    private final IdempotencyKeyRepository repository;

    public IdempotencyGuard(IdempotencyKeyRepository repository) {
        this.repository = repository;
    }

    public Decision claim(String key, String requestHash, UUID candidatePaymentId) {
        IdempotencyKey candidate = IdempotencyKey.create(key, requestHash, candidatePaymentId);
        IdempotencyKey claimed = repository.claim(candidate);

        if (claimed.paymentId().equals(candidatePaymentId)) {
            return new Decision(Outcome.PROCEED, candidatePaymentId);
        }
        if (!claimed.requestHash().equals(requestHash)) {
            throw new IdempotencyKeyConflictException(key);
        }
        return new Decision(Outcome.REPLAY, claimed.paymentId());
    }
}
