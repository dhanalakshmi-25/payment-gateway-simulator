package dev.dhanalakshmi.paymentgateway.tokenization.domain;

import java.time.Instant;
import java.util.UUID;

public final class CardToken {

    private final UUID id;
    private final byte[] encryptedPayload;
    private final CardSummary summary;
    private final Instant createdAt;
    private final Instant expiresAt;
    private final boolean used;

    private CardToken(UUID id, byte[] encryptedPayload, CardSummary summary, Instant createdAt, Instant expiresAt, boolean used) {
        this.id = id;
        this.encryptedPayload = encryptedPayload;
        this.summary = summary;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.used = used;
    }

    public static CardToken issue(byte[] encryptedPayload, CardSummary summary, Instant expiresAt) {
        return new CardToken(UUID.randomUUID(), encryptedPayload, summary, Instant.now(), expiresAt, false);
    }

    public CardToken markUsed() {
        return new CardToken(id, encryptedPayload, summary, createdAt, expiresAt, true);
    }

    public boolean isExpired(Instant now) {
        return now.isAfter(expiresAt);
    }

    public UUID id() {
        return id;
    }

    public byte[] encryptedPayload() {
        return encryptedPayload;
    }

    public CardSummary summary() {
        return summary;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant expiresAt() {
        return expiresAt;
    }

    public boolean used() {
        return used;
    }
}
