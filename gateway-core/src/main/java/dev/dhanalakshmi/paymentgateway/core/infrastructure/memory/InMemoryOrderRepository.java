package dev.dhanalakshmi.paymentgateway.core.infrastructure.memory;

import dev.dhanalakshmi.paymentgateway.core.domain.order.Order;
import dev.dhanalakshmi.paymentgateway.core.domain.order.OrderRepository;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryOrderRepository implements OrderRepository {

    private final Map<UUID, Order> store = new ConcurrentHashMap<>();

    @Override
    public void save(Order order) {
        store.put(order.id(), order);
    }

    @Override
    public Optional<Order> findById(UUID id) {
        return Optional.ofNullable(store.get(id));
    }
}
