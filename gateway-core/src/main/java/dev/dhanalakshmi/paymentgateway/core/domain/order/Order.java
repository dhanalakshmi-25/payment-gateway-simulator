package dev.dhanalakshmi.paymentgateway.core.domain.order;

import dev.dhanalakshmi.paymentgateway.core.domain.common.Money;

import java.time.Instant;
import java.util.UUID;

public final class Order {

    private final UUID id;
    private final UUID merchantId;
    private final Money amount;
    private final String receipt;
    private final Instant createdAt;
    private OrderStatus status;

    private Order(UUID id, UUID merchantId, Money amount, String receipt, Instant createdAt, OrderStatus status) {
        this.id = id;
        this.merchantId = merchantId;
        this.amount = amount;
        this.receipt = receipt;
        this.createdAt = createdAt;
        this.status = status;
    }

    public static Order create(UUID merchantId, Money amount, String receipt) {
        if (amount.isNegative() || amount.isZero()) {
            throw new IllegalArgumentException("order amount must be positive: " + amount);
        }
        return new Order(UUID.randomUUID(), merchantId, amount, receipt, Instant.now(), OrderStatus.CREATED);
    }

    public void markAttempted() {
        requireStatus(OrderStatus.CREATED);
        status = OrderStatus.ATTEMPTED;
    }

    public void markPaid() {
        requireStatus(OrderStatus.CREATED, OrderStatus.ATTEMPTED);
        status = OrderStatus.PAID;
    }

    public void markExpired() {
        requireStatus(OrderStatus.CREATED, OrderStatus.ATTEMPTED);
        status = OrderStatus.EXPIRED;
    }

    public void markCancelled() {
        requireStatus(OrderStatus.CREATED);
        status = OrderStatus.CANCELLED;
    }

    private void requireStatus(OrderStatus... allowed) {
        for (OrderStatus candidate : allowed) {
            if (status == candidate) {
                return;
            }
        }
        throw new IllegalStateException("order " + id + " cannot transition from " + status);
    }

    public UUID id() {
        return id;
    }

    public UUID merchantId() {
        return merchantId;
    }

    public Money amount() {
        return amount;
    }

    public String receipt() {
        return receipt;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public OrderStatus status() {
        return status;
    }
}
