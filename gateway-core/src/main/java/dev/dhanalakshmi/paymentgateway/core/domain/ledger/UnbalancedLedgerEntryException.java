package dev.dhanalakshmi.paymentgateway.core.domain.ledger;

import dev.dhanalakshmi.paymentgateway.core.domain.common.Money;

public class UnbalancedLedgerEntryException extends RuntimeException {

    public UnbalancedLedgerEntryException(Money debits, Money credits) {
        super("ledger entry group does not balance: debits=" + debits + " credits=" + credits);
    }
}
