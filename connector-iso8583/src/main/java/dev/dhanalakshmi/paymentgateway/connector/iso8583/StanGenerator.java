package dev.dhanalakshmi.paymentgateway.connector.iso8583;

import java.util.UUID;

/**
 * Deterministic 6-digit STAN from a payment id — same paymentId always maps to the same
 * STAN, no state, idempotent across retries. Built on {@link UUID#hashCode()} (the JDK's
 * own bit-mixing) rather than hand-rolling a half-XOR, and {@link Math#floorMod} so a
 * negative hashCode can never produce a negative STAN.
 */
public final class StanGenerator {

    private static final int STAN_RANGE = 1_000_000;

    private StanGenerator() {
    }

    public static int forPaymentId(UUID paymentId) {
        return Math.floorMod(paymentId.hashCode(), STAN_RANGE);
    }
}
