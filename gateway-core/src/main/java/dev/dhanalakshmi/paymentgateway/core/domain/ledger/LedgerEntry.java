package dev.dhanalakshmi.paymentgateway.core.domain.ledger;

import dev.dhanalakshmi.paymentgateway.core.domain.common.Money;

import java.time.Instant;
import java.util.UUID;

public record LedgerEntry(
        UUID id,
        LedgerAccountId accountId,
        UUID paymentId,
        EntryDirection direction,
        Money amount,
        Instant postedAt) {

    public static LedgerEntry of(LedgerAccountId accountId, UUID paymentId, EntryDirection direction, Money amount) {
        if (amount.isNegative() || amount.isZero()) {
            throw new IllegalArgumentException("ledger entry amount must be positive: " + amount);
        }
        return new LedgerEntry(UUID.randomUUID(), accountId, paymentId, direction, amount, Instant.now());
    }
}
