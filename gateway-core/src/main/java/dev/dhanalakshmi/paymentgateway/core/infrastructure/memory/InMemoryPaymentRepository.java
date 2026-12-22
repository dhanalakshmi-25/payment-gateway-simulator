package dev.dhanalakshmi.paymentgateway.core.infrastructure.memory;

import dev.dhanalakshmi.paymentgateway.core.domain.payment.Payment;
import dev.dhanalakshmi.paymentgateway.core.domain.payment.PaymentRepository;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryPaymentRepository implements PaymentRepository {

    private final Map<UUID, Payment> store = new ConcurrentHashMap<>();

    @Override
    public void save(Payment payment) {
        store.put(payment.id(), payment);
    }

    @Override
    public Optional<Payment> findById(UUID id) {
        return Optional.ofNullable(store.get(id));
    }
}
