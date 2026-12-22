package dev.dhanalakshmi.paymentgateway.core.domain.ledger;

import dev.dhanalakshmi.paymentgateway.core.domain.common.Money;

import java.util.List;

public class LedgerReconciliationService {

    private final LedgerRepository ledgerRepository;

    public LedgerReconciliationService(LedgerRepository ledgerRepository) {
        this.ledgerRepository = ledgerRepository;
    }

    public void verifyBalanced(String currency) {
        List<LedgerEntry> entries = ledgerRepository.findAll();
        Money debits = Money.zero(currency);
        Money credits = Money.zero(currency);

        for (LedgerEntry entry : entries) {
            if (entry.direction() == EntryDirection.DEBIT) {
                debits = debits.add(entry.amount());
            } else {
                credits = credits.add(entry.amount());
            }
        }

        if (!debits.equals(credits)) {
            throw new LedgerImbalanceException(debits, credits);
        }
    }
}
