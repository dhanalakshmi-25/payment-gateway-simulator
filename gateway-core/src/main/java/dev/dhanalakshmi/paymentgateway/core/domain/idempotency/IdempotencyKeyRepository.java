package dev.dhanalakshmi.paymentgateway.core.domain.idempotency;

public interface IdempotencyKeyRepository {

    /**
     * Atomically inserts {@code candidate} if no record exists for its key yet, otherwise
     * returns the record that won the race. Mirrors a DB unique constraint on first insert —
     * callers never see a window where two concurrent first-uses of the same key both "win".
     */
    IdempotencyKey claim(IdempotencyKey candidate);
}
