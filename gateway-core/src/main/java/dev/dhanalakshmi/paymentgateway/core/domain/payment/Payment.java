package dev.dhanalakshmi.paymentgateway.core.domain.payment;

import dev.dhanalakshmi.paymentgateway.core.domain.common.Money;

import java.time.Instant;
import java.util.UUID;

public final class Payment {

    private final UUID id;
    private final UUID orderId;
    private final UUID merchantId;
    private final Money amount;
    private final String cardToken;
    private final Instant createdAt;
    private PaymentStatus status;
    private String acquirerReference;
    private String failureReason;

    private Payment(UUID id, UUID orderId, UUID merchantId, Money amount, String cardToken, Instant createdAt, PaymentStatus status) {
        this.id = id;
        this.orderId = orderId;
        this.merchantId = merchantId;
        this.amount = amount;
        this.cardToken = cardToken;
        this.createdAt = createdAt;
        this.status = status;
    }

    public static Payment create(UUID id, UUID orderId, UUID merchantId, Money amount, String cardToken) {
        return new Payment(id, orderId, merchantId, amount, cardToken, Instant.now(), PaymentStatus.CREATED);
    }

    public static Payment create(UUID orderId, UUID merchantId, Money amount, String cardToken) {
        return create(UUID.randomUUID(), orderId, merchantId, amount, cardToken);
    }

    public void markCaptured(String acquirerReference) {
        requireStatus(PaymentStatus.CREATED);
        this.status = PaymentStatus.CAPTURED;
        this.acquirerReference = acquirerReference;
    }

    public void markDeclined(String reason) {
        requireStatus(PaymentStatus.CREATED);
        this.status = PaymentStatus.DECLINED;
        this.failureReason = reason;
    }

    public void markFailed(String reason) {
        requireStatus(PaymentStatus.CREATED);
        this.status = PaymentStatus.FAILED;
        this.failureReason = reason;
    }

    private void requireStatus(PaymentStatus expected) {
        if (status != expected) {
            throw new IllegalStateException("payment " + id + " cannot transition from " + status);
        }
    }

    public UUID id() {
        return id;
    }

    public UUID orderId() {
        return orderId;
    }

    public UUID merchantId() {
        return merchantId;
    }

    public Money amount() {
        return amount;
    }

    public String cardToken() {
        return cardToken;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public PaymentStatus status() {
        return status;
    }

    public String acquirerReference() {
        return acquirerReference;
    }

    public String failureReason() {
        return failureReason;
    }
}
