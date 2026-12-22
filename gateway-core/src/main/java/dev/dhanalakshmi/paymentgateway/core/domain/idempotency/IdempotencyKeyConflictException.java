package dev.dhanalakshmi.paymentgateway.core.domain.idempotency;

public class IdempotencyKeyConflictException extends RuntimeException {

    public IdempotencyKeyConflictException(String key) {
        super("idempotency key reused with a different request body: " + key);
    }
}
