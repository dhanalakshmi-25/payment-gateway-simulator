package dev.dhanalakshmi.paymentgateway.core.infrastructure.memory;

import dev.dhanalakshmi.paymentgateway.core.domain.idempotency.IdempotencyKey;
import dev.dhanalakshmi.paymentgateway.core.domain.idempotency.IdempotencyKeyRepository;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryIdempotencyKeyRepository implements IdempotencyKeyRepository {

    private final Map<String, IdempotencyKey> store = new ConcurrentHashMap<>();

    @Override
    public IdempotencyKey claim(IdempotencyKey candidate) {
        IdempotencyKey existing = store.putIfAbsent(candidate.key(), candidate);
        return existing == null ? candidate : existing;
    }
}
