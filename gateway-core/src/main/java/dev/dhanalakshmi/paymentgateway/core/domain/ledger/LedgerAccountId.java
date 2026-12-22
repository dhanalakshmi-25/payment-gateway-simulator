package dev.dhanalakshmi.paymentgateway.core.domain.ledger;

import java.util.UUID;

public final class LedgerAccountId {

    private final String value;

    private LedgerAccountId(String value) {
        this.value = value;
    }

    public static LedgerAccountId merchant(UUID merchantId) {
        return new LedgerAccountId("MERCHANT:" + merchantId);
    }

    public static LedgerAccountId platformSuspense() {
        return new LedgerAccountId("PLATFORM:SUSPENSE");
    }

    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof LedgerAccountId that)) return false;
        return value.equals(that.value);
    }

    @Override
    public int hashCode() {
        return value.hashCode();
    }

    @Override
    public String toString() {
        return value;
    }
}
