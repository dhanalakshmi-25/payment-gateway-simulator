package dev.dhanalakshmi.paymentgateway.core.domain.ledger;

import dev.dhanalakshmi.paymentgateway.core.domain.common.Money;

import java.util.List;
import java.util.UUID;

public class LedgerService {

    private final LedgerRepository ledgerRepository;

    public LedgerService(LedgerRepository ledgerRepository) {
        this.ledgerRepository = ledgerRepository;
    }

    public void postCapture(UUID merchantId, UUID paymentId, Money amount) {
        LedgerEntry debit = LedgerEntry.of(LedgerAccountId.platformSuspense(), paymentId, EntryDirection.DEBIT, amount);
        LedgerEntry credit = LedgerEntry.of(LedgerAccountId.merchant(merchantId), paymentId, EntryDirection.CREDIT, amount);
        post(List.of(debit, credit));
    }

    public void post(List<LedgerEntry> entries) {
        requireBalanced(entries);
        ledgerRepository.postAll(entries);
    }

    private void requireBalanced(List<LedgerEntry> entries) {
        if (entries.isEmpty()) {
            throw new IllegalArgumentException("cannot post an empty ledger entry group");
        }

        String currency = entries.get(0).amount().currency();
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
            throw new UnbalancedLedgerEntryException(debits, credits);
        }
    }
}
