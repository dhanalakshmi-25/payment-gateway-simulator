package dev.dhanalakshmi.paymentgateway.core.domain.ledger;

import dev.dhanalakshmi.paymentgateway.core.domain.common.Money;

public class LedgerImbalanceException extends RuntimeException {

    public LedgerImbalanceException(Money totalDebits, Money totalCredits) {
        super("ledger does not reconcile: total debits=" + totalDebits + " total credits=" + totalCredits);
    }
}
